package com.jimuqu.common.satoken.core;

import com.jimuqu.Application;
import org.junit.jupiter.api.Test;
import org.noear.solon.Solon;
import org.noear.solon.annotation.Inject;
import org.noear.solon.cache.redisson.RedissonCacheService;
import org.noear.solon.test.SolonTest;
import org.redisson.api.RBucket;
import org.redisson.api.RedissonClient;

import java.time.Duration;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 验证 Sa-Token 1.46 仍能读写沿用全局 codec 的历史字符串缓存。 */
@SolonTest(value = Application.class, env = "test", debug = false)
public class SaTokenRedisCodecIntegrationTest {

    /** 当前测试应用持有的 Redis 缓存客户端。 */
    @Inject
    private RedissonCacheService cacheService;

    /** 模拟 1.45 的原始 Bucket 写入，验证升级后的读取、更新、TTL 与删除。 */
    @Test
    void preservesLegacyBucketEncodingAndExpiration() {
        RedissonClient client = cacheService.client();
        assertEquals("redis://" + System.getenv("JIMU_TEST_REDIS_HOST") + ":"
                        + System.getenv("JIMU_TEST_REDIS_PORT"),
                client.getConfig().useSingleServer().getAddress(), "测试必须使用指定的隔离 Redis 实例");
        String prefix = Solon.cfg().get("jimuqu.cache.keyHeader") + ":codec-check:" + UUID.randomUUID();
        RBucket<String> legacy = client.getBucket(prefix + ":session");
        PrefixedSaTokenDaoForRedisson dao = new PrefixedSaTokenDaoForRedisson(client, prefix);
        try {
            legacy.set("existing-session", Duration.ofSeconds(60));
            assertEquals("existing-session", dao.get("session"));
            assertTrue(dao.getTimeout("session") > 0);

            dao.update("session", "updated-session");
            assertEquals("updated-session", legacy.get());
            assertTrue(legacy.remainTimeToLive() > 0);

            dao.updateTimeout("session", 120);
            assertTrue(dao.getTimeout("session") > 100);
            dao.delete("session");
            assertNull(legacy.get());
        } finally {
            legacy.delete();
        }
    }
}
