package com.mdframe.forge.starter.cache.managed;

import com.mdframe.forge.starter.cache.managed.annotation.ForgeCacheConfig;
import com.mdframe.forge.starter.cache.managed.annotation.ForgeCacheEvict;
import com.mdframe.forge.starter.cache.managed.annotation.ForgeCachePut;
import com.mdframe.forge.starter.cache.managed.annotation.ForgeCacheable;
import com.mdframe.forge.starter.cache.managed.aop.ForgeCacheAspect;
import com.mdframe.forge.starter.cache.managed.context.CacheIdentity;
import com.mdframe.forge.starter.cache.managed.definition.CacheDefinitionResolver;
import com.mdframe.forge.starter.cache.managed.enums.CacheMode;
import com.mdframe.forge.starter.cache.managed.enums.CacheScope;
import com.mdframe.forge.starter.cache.managed.key.ForgeCacheKeyResolver;
import com.mdframe.forge.starter.cache.managed.model.CacheDefinition;
import com.mdframe.forge.starter.cache.managed.properties.ManagedCacheProperties;
import com.mdframe.forge.starter.cache.managed.transaction.CacheTransactionExecutor;
import org.junit.jupiter.api.Test;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ForgeCacheAspectTest {

    @Test
    void emptyCollectionsShouldNotBeTreatedAsCacheableValues() {
        assertTrue(ForgeCacheAspect.isEmptyCacheValue(null));
        assertTrue(ForgeCacheAspect.isEmptyCacheValue(List.of()));
        assertTrue(ForgeCacheAspect.isEmptyCacheValue(Collections.emptyMap()));
        assertTrue(ForgeCacheAspect.isEmptyCacheValue(Optional.empty()));
        assertTrue(ForgeCacheAspect.isEmptyCacheValue(new String[0]));
        assertFalse(ForgeCacheAspect.isEmptyCacheValue(List.of("x")));
        assertFalse(ForgeCacheAspect.isEmptyCacheValue(""));
    }

    @Test
    void shouldApplyCacheablePutAndEvictAnnotations() {
        ManagedCacheProperties properties = new ManagedCacheProperties();
        properties.setApplicationCode("forge-admin");
        ForgeManagedCacheManager manager = new ForgeManagedCacheManager(null, properties);
        ForgeCacheKeyResolver keyResolver = new ForgeCacheKeyResolver(
                new com.fasterxml.jackson.databind.ObjectMapper(),
                () -> new CacheIdentity(null, null, null));
        ForgeCacheAspect aspect = new ForgeCacheAspect(
                manager,
                new CacheDefinitionResolver(properties),
                keyResolver,
                new CacheTransactionExecutor(),
                properties);

        SampleService target = new SampleService();
        AspectJProxyFactory factory = new AspectJProxyFactory(target);
        factory.addAspect(aspect);
        SampleService proxy = factory.getProxy();

        assertEquals("value-1", proxy.load("a"));
        assertEquals("value-1", proxy.load("a"));
        assertEquals(1, target.loadCount);

        assertEquals("manual", proxy.put("a", "manual"));
        assertEquals("manual", proxy.load("a"));
        assertEquals(1, target.loadCount);

        proxy.evict("a");
        assertEquals("value-2", proxy.load("a"));
        assertEquals(2, target.loadCount);
    }

    @Test
    void shouldProceedWhenKeyExpressionCannotBeEvaluated() {
        ManagedCacheProperties properties = new ManagedCacheProperties();
        properties.setApplicationCode("forge-admin");
        ForgeCacheAspect aspect = new ForgeCacheAspect(
                new ForgeManagedCacheManager(null, properties),
                new CacheDefinitionResolver(properties),
                new ForgeCacheKeyResolver(
                        new com.fasterxml.jackson.databind.ObjectMapper(),
                        () -> new CacheIdentity(null, null, null)),
                new CacheTransactionExecutor(),
                properties);

        InvalidKeyService target = new InvalidKeyService();
        AspectJProxyFactory factory = new AspectJProxyFactory(target);
        factory.addAspect(aspect);
        InvalidKeyService proxy = factory.getProxy();

        assertEquals("value-1", proxy.load("a"));
        assertEquals("value-2", proxy.load("a"));
        assertEquals(2, target.loadCount);
    }

    @Test
    void shouldInvokeBusinessMethodOnlyOnceWhenRequiredIdentityIsMissing() {
        ManagedCacheProperties properties = new ManagedCacheProperties();
        properties.setApplicationCode("forge-admin");
        ForgeCacheAspect aspect = new ForgeCacheAspect(
                new ForgeManagedCacheManager(null, properties),
                new CacheDefinitionResolver(properties),
                new ForgeCacheKeyResolver(
                        new com.fasterxml.jackson.databind.ObjectMapper(),
                        () -> new CacheIdentity(null, null, null)),
                new CacheTransactionExecutor(),
                properties);

        MissingIdentityService target = new MissingIdentityService();
        AspectJProxyFactory factory = new AspectJProxyFactory(target);
        factory.addAspect(aspect);
        MissingIdentityService proxy = factory.getProxy();

        assertThrows(IllegalStateException.class, () -> proxy.load("a"));
        assertEquals(1, target.loadCount);
    }

    @Test
    void shouldBypassCacheWhenDeclaredCacheNameIsMisspelled() {
        ManagedCacheProperties properties = new ManagedCacheProperties();
        properties.setApplicationCode("forge-admin");
        ForgeCacheAspect aspect = new ForgeCacheAspect(
                new ForgeManagedCacheManager(null, properties),
                new CacheDefinitionResolver(properties),
                new ForgeCacheKeyResolver(
                        new com.fasterxml.jackson.databind.ObjectMapper(),
                        () -> new CacheIdentity(null, null, null)),
                new CacheTransactionExecutor(),
                properties);

        MisspelledCacheService target = new MisspelledCacheService();
        AspectJProxyFactory factory = new AspectJProxyFactory(target);
        factory.addAspect(aspect);
        MisspelledCacheService proxy = factory.getProxy();

        assertEquals("value-1", proxy.load("a"));
        assertEquals("value-2", proxy.load("a"));
        assertEquals(2, target.loadCount);
    }

    @Test
    void shouldRestoreGenericCollectionElementsFromJsonCacheHit() throws NoSuchMethodException {
        ManagedCacheProperties properties = new ManagedCacheProperties();
        properties.setApplicationCode("forge-admin");
        ForgeManagedCacheManager manager = new ForgeManagedCacheManager(null, properties);
        CacheDefinitionResolver definitionResolver = new CacheDefinitionResolver(properties);
        GenericCollectionService target = new GenericCollectionService();
        CacheDefinition definition = definitionResolver.resolve(
                GenericCollectionService.class, "generic:collection-cache");
        String key = new ForgeCacheKeyResolver(
                new com.fasterxml.jackson.databind.ObjectMapper(),
                () -> new CacheIdentity(null, null, null))
                .resolve(
                        GenericCollectionService.class.getDeclaredMethod("load", String.class),
                        target,
                        new Object[]{"a"},
                        "#key",
                        CacheScope.GLOBAL,
                        null)
                .orElseThrow();
        manager.put(definition, key, List.of(Map.of("name", "cached")));
        ForgeCacheAspect aspect = new ForgeCacheAspect(
                manager,
                definitionResolver,
                new ForgeCacheKeyResolver(
                        new com.fasterxml.jackson.databind.ObjectMapper(),
                        () -> new CacheIdentity(null, null, null)),
                new CacheTransactionExecutor(),
                properties);

        AspectJProxyFactory factory = new AspectJProxyFactory(target);
        factory.addAspect(aspect);
        GenericCollectionService proxy = factory.getProxy();

        List<SamplePayload> result = proxy.load("a");

        assertEquals("cached", result.get(0).name());
        assertEquals(0, target.loadCount);
    }

    @Test
    void shouldEvictAndReloadGenericCollectionWhenCachedValueCannotBeRestored() throws NoSuchMethodException {
        ManagedCacheProperties properties = new ManagedCacheProperties();
        properties.setApplicationCode("forge-admin");
        ForgeManagedCacheManager manager = new ForgeManagedCacheManager(null, properties);
        CacheDefinitionResolver definitionResolver = new CacheDefinitionResolver(properties);
        GenericCollectionService target = new GenericCollectionService();
        CacheDefinition definition = definitionResolver.resolve(
                GenericCollectionService.class, "generic:collection-cache");
        ForgeCacheKeyResolver keyResolver = new ForgeCacheKeyResolver(
                new com.fasterxml.jackson.databind.ObjectMapper(),
                () -> new CacheIdentity(null, null, null));
        String key = keyResolver.resolve(
                        GenericCollectionService.class.getDeclaredMethod("load", String.class),
                        target,
                        new Object[]{"a"},
                        "#key",
                        CacheScope.GLOBAL,
                        null)
                .orElseThrow();
        manager.put(definition, key, List.of(Map.of("name", Map.of("invalid", true))));
        ForgeCacheAspect aspect = new ForgeCacheAspect(
                manager,
                definitionResolver,
                keyResolver,
                new CacheTransactionExecutor(),
                properties);

        AspectJProxyFactory factory = new AspectJProxyFactory(target);
        factory.addAspect(aspect);
        GenericCollectionService proxy = factory.getProxy();

        assertEquals("loaded", proxy.load("a").get(0).name());
        assertEquals("loaded", proxy.load("a").get(0).name());
        assertEquals(1, target.loadCount);
    }

    @ForgeCacheConfig(
            name = "sample:cache",
            mode = CacheMode.LOCAL,
            allowedModes = CacheMode.LOCAL,
            scope = CacheScope.GLOBAL,
            localTtlSeconds = 60,
            redisTtlSeconds = 300,
            localMaxSize = 100)
    static class SampleService {

        private int loadCount;

        @ForgeCacheable(cacheName = "sample:cache", key = "#key")
        public String load(String key) {
            loadCount++;
            return "value-" + loadCount;
        }

        @ForgeCachePut(cacheName = "sample:cache", key = "#key")
        public String put(String key, String value) {
            return value;
        }

        @ForgeCacheEvict(cacheName = "sample:cache", key = "#key")
        public void evict(String key) {
        }
    }

    @ForgeCacheConfig(
            name = "invalid:key-cache",
            mode = CacheMode.LOCAL,
            allowedModes = CacheMode.LOCAL,
            scope = CacheScope.GLOBAL)
    static class InvalidKeyService {

        private int loadCount;

        @ForgeCacheable(cacheName = "invalid:key-cache", key = "#missing.value")
        public String load(String key) {
            loadCount++;
            return "value-" + loadCount;
        }
    }

    @ForgeCacheConfig(name = "missing:identity-cache", mode = CacheMode.LOCAL, scope = CacheScope.TENANT)
    static class MissingIdentityService {

        private int loadCount;

        @ForgeCacheable(cacheName = "missing:identity-cache", key = "#key")
        public String load(String key) {
            loadCount++;
            throw new IllegalStateException("business failure");
        }
    }

    @ForgeCacheConfig(
            name = "declared:cache",
            mode = CacheMode.LOCAL,
            allowedModes = CacheMode.LOCAL,
            scope = CacheScope.GLOBAL)
    static class MisspelledCacheService {

        private int loadCount;

        @ForgeCacheable(cacheName = "declared:typo", key = "#key")
        public String load(String key) {
            loadCount++;
            return "value-" + loadCount;
        }
    }

    @ForgeCacheConfig(
            name = "generic:collection-cache",
            mode = CacheMode.LOCAL,
            allowedModes = CacheMode.LOCAL,
            scope = CacheScope.GLOBAL)
    static class GenericCollectionService {

        private int loadCount;

        @ForgeCacheable(cacheName = "generic:collection-cache", key = "#key")
        public List<SamplePayload> load(String key) {
            loadCount++;
            return List.of(new SamplePayload("loaded"));
        }
    }

    private record SamplePayload(String name) {
    }
}
