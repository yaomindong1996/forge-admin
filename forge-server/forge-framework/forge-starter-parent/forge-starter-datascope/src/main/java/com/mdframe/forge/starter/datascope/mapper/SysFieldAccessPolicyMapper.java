package com.mdframe.forge.starter.datascope.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mdframe.forge.starter.datascope.entity.SysFieldAccessPolicy;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface SysFieldAccessPolicyMapper extends BaseMapper<SysFieldAccessPolicy> {

    List<SysFieldAccessPolicy> selectAllActive();

    List<SysFieldAccessPolicy> selectByObject(@Param("tenantId") Long tenantId,
                                              @Param("objectCode") String objectCode);

    int logicalDeleteByObject(@Param("tenantId") Long tenantId,
                              @Param("objectCode") String objectCode,
                              @Param("updateBy") Long updateBy);

    List<String> selectDistinctObjectCodes(@Param("tenantId") Long tenantId);

    List<SysFieldAccessPolicy> selectByTenant(@Param("tenantId") Long tenantId);
}
