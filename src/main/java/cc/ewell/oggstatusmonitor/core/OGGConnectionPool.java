package cc.ewell.oggstatusmonitor.core;

import com.goldengate.gdsc.server.net.ggsci.ConnectException;
import com.goldengate.gdsc.server.net.ggsci.Connection;
import com.goldengate.gdsc.server.net.ggsci.Response;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
public class OGGConnectionPool {
    private final Map<String, ConnectionWrapper> connectionPool = new ConcurrentHashMap<>();
    private static final int MAX_POOL_SIZE = 50; // 最大连接数
    //private static final long CONNECTION_TIMEOUT = 600000; // 连接超时时间（毫秒）
    private static final long CONNECTION_MAX_AGE = 3600000; // 连接最大存活时间（毫秒）

    @Autowired
    private OGGConnectionManager connectionManager;

    public Connection getConnection(String ip, int port) throws ConnectException {
        String key = ip + ":" + port;
        ConnectionWrapper wrapper = connectionPool.get(key);
        
        // 检查连接是否可用
        if (wrapper == null || !isConnectionAlive(wrapper)) {
            // 连接不可用，重新创建
            if (wrapper != null) {
                closeConnection(wrapper.getConnection());
            }
            
            // 检查连接池大小
            if (connectionPool.size() >= MAX_POOL_SIZE) {
                log.warn("连接池已满，当前大小: {}", connectionPool.size());
                // 可以实现更复杂的连接池管理策略，如移除最旧的连接
            }
            
            Connection conn = connectionManager.getConnection(ip, port);
            wrapper = new ConnectionWrapper(conn);
            connectionPool.put(key, wrapper);
            log.info("创建新连接并添加到池中: {}", key);
        } else {
            // 更新连接使用时间
            wrapper.updateLastUsedTime();
            log.debug("从池中获取连接: {}", key);
        }

        return wrapper.getConnection();
    }

    public void releaseConnection(String ip, int port) {
        String key = ip + ":" + port;
        ConnectionWrapper wrapper = connectionPool.get(key);
        if (wrapper != null && !wrapper.getConnection().isSessionClosed()) {
            // 不真正关闭连接，而是保留在池中
            wrapper.updateLastUsedTime();
            log.debug("连接 {} 已归还到池中", key);
        }
    }

    public void closeAllConnections() {
        for (ConnectionWrapper wrapper : connectionPool.values()) {
            closeConnection(wrapper.getConnection());
        }
        connectionPool.clear();
        log.info("所有连接已关闭，连接池已清空");
    }
    
    /**
     * 定期清理过期连接
     */
    public void cleanExpiredConnections() {
        long currentTime = System.currentTimeMillis();
        connectionPool.entrySet().removeIf(entry -> {
            ConnectionWrapper wrapper = entry.getValue();
            if (currentTime - wrapper.getLastUsedTime() > CONNECTION_MAX_AGE) {
                log.info("清理过期连接: {}", entry.getKey());
                closeConnection(wrapper.getConnection());
                return true;
            }
            return false;
        });
    }
    
    /**
     * 检测连接是否可用
     * <p>
     * 通过执行轻量级命令来检测连接是否可用
     * </p>
     * @param wrapper 连接包装器
     * @return boolean 连接是否可用，true：可用，false：不可用
     */
    private boolean isConnectionAlive(ConnectionWrapper wrapper) {
       
        
        // 检查连接是否关闭
        if (wrapper.getConnection().isSessionClosed()) {
            log.warn("连接已关闭: {}", wrapper.getConnection());
            return false;
        }
        
        // 执行轻量级命令检测连接
        try {
            // 使用更轻量级的命令进行健康检查
            Response test = wrapper.getConnection().ggsciCmd("HELP");
            return test.getStatus() == Response.CMD_STATUS_SUCCESS;
        } catch (Exception e) {
            log.warn("连接健康检查失败: {}", e.getMessage());
            return false;
        }
    }
    
    /**
     * 关闭连接
     */
    private void closeConnection(Connection conn) {
        if (conn != null) {
            try {
                conn.close();
                log.debug("连接已关闭");
            } catch (Exception e) {
                log.error("关闭连接失败: {}", e.getMessage());
            }
        }
    }
    
    /**
     * 连接包装器，用于管理连接的元数据
     */
    private static class ConnectionWrapper {
        private final Connection connection;
        private long lastUsedTime;
        
        public ConnectionWrapper(Connection connection) {
            this.connection = connection;
            this.lastUsedTime = System.currentTimeMillis();
        }
        
        public Connection getConnection() {
            return connection;
        }
        
        public long getLastUsedTime() {
            return lastUsedTime;
        }
        
        public void updateLastUsedTime() {
            this.lastUsedTime = System.currentTimeMillis();
        }
    }

}

