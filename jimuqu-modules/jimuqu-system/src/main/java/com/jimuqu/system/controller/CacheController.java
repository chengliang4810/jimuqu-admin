package com.jimuqu.system.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.jimuqu.common.redis.utils.RedisUtils;
import com.jimuqu.common.web.core.BaseController;
import com.jimuqu.system.domain.vo.CacheListInfoVo;
import org.noear.solon.annotation.Controller;
import org.noear.solon.annotation.Get;
import org.noear.solon.annotation.Mapping;

import org.redisson.api.RedissonClient;
import org.redisson.api.redisnode.RedisNode;
import org.redisson.api.redisnode.RedisNodes;
import org.redisson.config.Config;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * Redis 缓存监控。
 */
@Controller
@Mapping("/monitor/cache")
public class CacheController extends BaseController {

    /** 读取当前 Redis 数据节点的信息及命令统计。 */
    @Get
    @Mapping
    @SaCheckPermission("monitor:cache:list")
    public CacheListInfoVo getInfo() {
        RedissonClient client = RedisUtils.getClient();
        RedisNode node = monitoringNode(client);

        Map<String, String> rawInfo = node.info(RedisNode.InfoSection.ALL);
        Map<String, String> commandInfo = node.info(RedisNode.InfoSection.COMMANDSTATS);
        Properties info = new Properties();
        info.putAll(rawInfo);
        List<Map<String, String>> commandStats = new ArrayList<>();
        commandInfo.forEach((key, value) -> {
            Map<String, String> item = new HashMap<>(2);
            item.put("name", key.startsWith("cmdstat_") ? key.substring(8) : key);
            item.put("value", extractCalls(value));
            commandStats.add(item);
        });
        CacheListInfoVo result = new CacheListInfoVo();
        result.setInfo(info);
        result.setDbSize(client.getKeys().count());
        result.setCommandStats(commandStats);
        return result;
    }

    /** 按客户端部署模式选择数据节点，哨兵模式读取主节点而非哨兵进程。 */
    static RedisNode monitoringNode(RedissonClient client) {
        Config config = client.getConfig();
        RedisNode node;
        if (config.isSingleConfig()) {
            node = client.getRedisNodes(RedisNodes.SINGLE).getInstance();
        } else if (config.isClusterConfig()) {
            node = client.getRedisNodes(RedisNodes.CLUSTER).getMasters().stream().findFirst().orElse(null);
        } else if (config.isSentinelConfig()) {
            node = client.getRedisNodes(RedisNodes.SENTINEL_MASTER_SLAVE).getMaster();
        } else {
            node = client.getRedisNodes(RedisNodes.MASTER_SLAVE).getMaster();
        }
        if (node == null) {
            throw new IllegalStateException("Redis 节点不可用");
        }
        return node;
    }

    /** 从 Redis 命令统计条目中提取调用次数。 */

    private String extractCalls(String value) {
        if (value == null) {
            return "0";
        }
        int start = value.indexOf("calls=");
        if (start < 0) {
            return "0";
        }
        start += "calls=".length();
        int end = value.indexOf(',', start);
        return end < 0 ? value.substring(start) : value.substring(start, end);
    }
}
