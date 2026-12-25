package com.mdframe.forge.plugin.data.support;

import com.mdframe.forge.starter.core.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 数据连接安全校验：限制 JDBC 驱动/协议白名单、拒绝危险连接参数与内网探测目标。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataConnectionSecurityValidator {

    private static final Map<String, DriverSpec> SPECS = new LinkedHashMap<>();

    static {
        SPECS.put("MYSQL", new DriverSpec(
                List.of("jdbc:mysql:", "jdbc:mariadb:"),
                Set.of("com.mysql.cj.jdbc.Driver", "com.mysql.jdbc.Driver", "org.mariadb.jdbc.Driver")));
        SPECS.put("POSTGRESQL", new DriverSpec(
                List.of("jdbc:postgresql:"),
                Set.of("org.postgresql.Driver")));
        SPECS.put("SQLSERVER", new DriverSpec(
                List.of("jdbc:sqlserver:"),
                Set.of("com.microsoft.sqlserver.jdbc.SQLServerDriver")));
    }

    private static final List<String> FORBIDDEN_URL_TOKENS = List.of(
            "autodeserialize",
            "allowloadlocalinfile",
            "allowurlinlocalinfile",
            "allowlocalinfile",
            "allowmultiqueries",
            "socketfactory",
            "loggerfile",
            "statementinterceptors",
            "detectcustomcollations",
            "allowpublickeyretrieval"
    );

    private final SqlSafetyValidator sqlSafetyValidator;

    /**
     * 校验数据连接配置；admin 为 true 时允许连接内网/回环地址（需显式管理员权限）。
     */
    public void validate(String dbType, String driverClassName, String jdbcUrl, String testSql, boolean admin) {
        if (StringUtils.isBlank(dbType)) {
            throw new BusinessException("数据库类型不能为空");
        }
        if (StringUtils.isBlank(driverClassName)) {
            throw new BusinessException("驱动类名不能为空");
        }
        if (StringUtils.isBlank(jdbcUrl)) {
            throw new BusinessException("JDBC连接地址不能为空");
        }
        String family = normalizeDbType(dbType);
        DriverSpec spec = SPECS.get(family);
        if (spec == null) {
            throw new BusinessException("不支持的数据库类型: " + dbType);
        }
        String driver = driverClassName.trim();
        if (!spec.drivers().contains(driver)) {
            throw new BusinessException("不支持的驱动类: " + driver);
        }
        String normalizedUrl = jdbcUrl.trim();
        String lowerUrl = normalizedUrl.toLowerCase(Locale.ROOT);
        if (spec.protocols().stream().noneMatch(lowerUrl::startsWith)) {
            throw new BusinessException("JDBC 协议与数据库类型不匹配");
        }
        for (String token : FORBIDDEN_URL_TOKENS) {
            if (lowerUrl.contains(token)) {
                throw new BusinessException("JDBC 连接参数包含不允许的选项: " + token);
            }
        }
        for (String host : extractHosts(normalizedUrl, family)) {
            validateHost(host, admin);
        }
        if (StringUtils.isNotBlank(testSql)) {
            try {
                sqlSafetyValidator.validate(testSql);
            } catch (IllegalArgumentException exception) {
                throw new BusinessException(exception.getMessage());
            }
        }
    }

    static String normalizeDbType(String dbType) {
        String value = dbType.trim().toUpperCase(Locale.ROOT).replace('-', '_');
        if ("MYSQL".equals(value) || "MARIADB".equals(value)) {
            return "MYSQL";
        }
        if ("POSTGRES".equals(value) || "PG".equals(value) || "POSTGRESQL".equals(value)) {
            return "POSTGRESQL";
        }
        if ("SQLSERVER".equals(value) || "MSSQL".equals(value) || "SQL_SERVER".equals(value)
                || "MICROSOFT_SQL_SERVER".equals(value)) {
            return "SQLSERVER";
        }
        return value;
    }

    static List<String> extractHosts(String jdbcUrl, String family) {
        if ("SQLSERVER".equals(family)) {
            return extractSqlServerHosts(jdbcUrl);
        }
        return extractMysqlOrPostgresHosts(jdbcUrl);
    }

    private static List<String> extractSqlServerHosts(String jdbcUrl) {
        String rest = jdbcUrl.substring("jdbc:sqlserver://".length());
        rest = cutAtFirstSeparator(rest, ';', '/', '?', '\\');
        if (rest.isBlank()) {
            return List.of();
        }
        return List.of(stripHost(rest));
    }

    private static List<String> extractMysqlOrPostgresHosts(String jdbcUrl) {
        String rest = jdbcUrl.substring(mysqlOrPostgresPrefix(jdbcUrl).length());
        rest = cutAtFirstSeparator(rest, '/', '?');
        if (rest.isBlank()) {
            return List.of();
        }
        List<String> hosts = new java.util.ArrayList<>();
        for (String item : rest.split(",")) {
            String host = stripHost(extractAddressHost(item.trim()));
            if (!host.isBlank()) {
                hosts.add(host);
            }
        }
        return hosts;
    }

    private static String mysqlOrPostgresPrefix(String jdbcUrl) {
        String lower = jdbcUrl.toLowerCase(Locale.ROOT);
        if (lower.startsWith("jdbc:mariadb://")) {
            return "jdbc:mariadb://";
        }
        if (lower.startsWith("jdbc:mysql://")) {
            return "jdbc:mysql://";
        }
        return "jdbc:postgresql://";
    }

    private static String cutAtFirstSeparator(String value, char... separators) {
        int end = value.length();
        for (char separator : separators) {
            int index = value.indexOf(separator);
            if (index >= 0 && index < end) {
                end = index;
            }
        }
        return value.substring(0, end);
    }

    private static String extractAddressHost(String host) {
        int addressHost = host.toLowerCase(Locale.ROOT).indexOf("host=");
        if (addressHost < 0) {
            return host;
        }
        String extracted = host.substring(addressHost + 5);
        int amp = extracted.indexOf(')');
        if (amp >= 0) {
            return extracted.substring(0, amp);
        }
        return extracted;
    }

    private static String stripHost(String authority) {
        String host = authority.trim();
        if (host.startsWith("[")) {
            int close = host.indexOf(']');
            return close > 0 ? host.substring(1, close) : host;
        }
        int firstColon = host.indexOf(':');
        int lastColon = host.lastIndexOf(':');
        if (firstColon >= 0 && firstColon == lastColon) {
            return host.substring(0, firstColon);
        }
        return host;
    }

    static boolean isInternalHost(String host) {
        String normalized = normalizeHost(host);
        if (isNamedOrUnspecifiedLoopback(normalized) || isInternalIpv6(normalized)) {
            return true;
        }
        return isInternalIpv4(normalized);
    }

    private static String normalizeHost(String host) {
        String normalized = host == null ? "" : host.trim().toLowerCase(Locale.ROOT);
        if (normalized.startsWith("[") && normalized.endsWith("]")) {
            return normalized.substring(1, normalized.length() - 1);
        }
        return normalized;
    }

    private static boolean isNamedOrUnspecifiedLoopback(String host) {
        return host.isBlank()
                || "localhost".equals(host)
                || "localhost.localdomain".equals(host)
                || "::1".equals(host)
                || "0:0:0:0:0:0:0:1".equals(host)
                || "0.0.0.0".equals(host);
    }

    private static boolean isInternalIpv6(String host) {
        return host.startsWith("fe80:") || host.startsWith("fc") || host.startsWith("fd");
    }

    private static boolean isInternalIpv4(String host) {
        String[] parts = host.split("\\.");
        if (parts.length != 4) {
            return false;
        }
        try {
            int a = Integer.parseInt(parts[0]);
            int b = Integer.parseInt(parts[1]);
            Integer.parseInt(parts[2]);
            int d = Integer.parseInt(parts[3]);
            return isPrivateOrSpecialIpv4(a, b, d);
        } catch (NumberFormatException ignored) {
            return false;
        }
    }

    private static boolean isPrivateOrSpecialIpv4(int a, int b, int d) {
        return isLoopbackOrClassAPrivate(a, d)
                || isRfc1918OrLinkLocal(a, b)
                || isSharedOrBenchmarkIpv4(a, b);
    }

    private static boolean isLoopbackOrClassAPrivate(int a, int d) {
        return a == 127 || a == 10 || a == 0 || (a == 127 && d == 1);
    }

    private static boolean isRfc1918OrLinkLocal(int a, int b) {
        return (a == 169 && b == 254)
                || (a == 172 && b >= 16 && b <= 31)
                || (a == 192 && b == 168);
    }

    private static boolean isSharedOrBenchmarkIpv4(int a, int b) {
        return (a == 100 && b >= 64 && b <= 127)
                || (a == 198 && (b == 18 || b == 19));
    }

    static void validateHost(String host, boolean admin) {
        boolean internal = isInternalHost(host);
        if (!internal) {
            try {
                for (InetAddress address : InetAddress.getAllByName(host)) {
                    if (address.isAnyLocalAddress() || address.isLoopbackAddress()
                            || address.isLinkLocalAddress() || address.isSiteLocalAddress()) {
                        internal = true;
                        break;
                    }
                }
            } catch (UnknownHostException exception) {
                throw new BusinessException("无法解析数据连接主机: " + host);
            }
        }
        if (internal && !admin) {
            throw new BusinessException("数据连接目标不允许指向回环或内网地址: " + host);
        }
        if (internal) {
            log.warn("[DataConnection] 管理员使用内网/回环数据连接目标: {}", host);
        }
    }

    private record DriverSpec(List<String> protocols, Set<String> drivers) {
    }
}
