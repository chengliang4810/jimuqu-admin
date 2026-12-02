package com.jimuqu.system.controller;

import org.junit.jupiter.api.Test;
import org.redisson.api.RedissonClient;
import org.redisson.api.redisnode.RedisCluster;
import org.redisson.api.redisnode.RedisClusterMaster;
import org.redisson.api.redisnode.RedisMaster;
import org.redisson.api.redisnode.RedisMasterSlave;
import org.redisson.api.redisnode.RedisNodes;
import org.redisson.api.redisnode.RedisSentinelMasterSlave;
import org.redisson.api.redisnode.RedisSingle;
import org.redisson.config.Config;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** 验证 Redisson 4 节点监控在不同部署模式下选择正确的数据节点。 */
class CacheControllerNodeTest {

    /** 单机配置读取当前实例。 */
    @Test
    void selectsTheSingleDataNode() {
        Config config = new Config();
        config.useSingleServer().setAddress("redis://127.0.0.1:6379");
        RedissonClient client = client(config);
        RedisSingle nodes = mock(RedisSingle.class);
        RedisMaster master = mock(RedisMaster.class);
        when(client.getRedisNodes(RedisNodes.SINGLE)).thenReturn(nodes);
        when(nodes.getInstance()).thenReturn(master);
        assertSame(master, CacheController.monitoringNode(client));
    }

    /** 集群配置读取主节点，并明确拒绝空节点列表。 */
    @Test
    void selectsAClusterMasterAndRejectsAnEmptyCluster() {
        Config config = new Config();
        config.useClusterServers().addNodeAddress("redis://127.0.0.1:6379");
        RedissonClient client = client(config);
        RedisCluster nodes = mock(RedisCluster.class);
        RedisClusterMaster master = mock(RedisClusterMaster.class);
        when(client.getRedisNodes(RedisNodes.CLUSTER)).thenReturn(nodes);
        when(nodes.getMasters()).thenReturn(List.of(master), List.of());
        assertSame(master, CacheController.monitoringNode(client));
        assertThrows(IllegalStateException.class, () -> CacheController.monitoringNode(client));
    }

    /** 哨兵配置必须读取数据主节点。 */
    @Test
    void selectsTheSentinelManagedMaster() {
        Config config = new Config();
        config.useSentinelServers().setMasterName("master").addSentinelAddress("redis://127.0.0.1:26379");
        RedissonClient client = client(config);
        RedisSentinelMasterSlave nodes = mock(RedisSentinelMasterSlave.class);
        RedisMaster master = mock(RedisMaster.class);
        when(client.getRedisNodes(RedisNodes.SENTINEL_MASTER_SLAVE)).thenReturn(nodes);
        when(nodes.getMaster()).thenReturn(master);
        assertSame(master, CacheController.monitoringNode(client));
    }

    /** 普通主从配置读取主节点。 */
    @Test
    void selectsTheMasterInMasterSlaveMode() {
        Config config = new Config();
        config.useMasterSlaveServers().setMasterAddress("redis://127.0.0.1:6379");
        assertMasterSlaveSelection(config);
    }

    /** 复制配置使用同一主从节点接口。 */
    @Test
    void selectsTheMasterInReplicatedMode() {
        Config config = new Config();
        config.useReplicatedServers().addNodeAddress("redis://127.0.0.1:6379");
        assertMasterSlaveSelection(config);
    }

    /** 验证主从节点接口能解析出当前主节点。 */
    private void assertMasterSlaveSelection(Config config) {
        RedissonClient client = client(config);
        RedisMasterSlave nodes = mock(RedisMasterSlave.class);
        RedisMaster master = mock(RedisMaster.class);
        when(client.getRedisNodes(RedisNodes.MASTER_SLAVE)).thenReturn(nodes);
        when(nodes.getMaster()).thenReturn(master);
        assertSame(master, CacheController.monitoringNode(client));
    }

    /** 为节点选择测试创建不建立网络连接的客户端。 */
    private RedissonClient client(Config config) {
        RedissonClient client = mock(RedissonClient.class);
        when(client.getConfig()).thenReturn(config);
        return client;
    }
}
