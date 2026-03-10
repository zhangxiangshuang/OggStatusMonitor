package cc.ewell.oggstatusmonitor.core;

import com.goldengate.gdsc.server.net.ggsci.ConnectException;
import com.goldengate.gdsc.server.net.ggsci.Connection;
import com.goldengate.gdsc.server.net.ggsci.Response;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class OGGConnectionManager {

    /**
     * 创建连接
     * @param host 服务器IP地址
     * @param port 服务器端口号
     * @return Connection 可用的Connection对象
     * @throws ConnectException 当创建连接失败时抛出
     */
    public Connection getConnection(String host, int port) throws ConnectException {
        String key = host + ":" + port;
        try {
            // 1. 创建连接对象（构造函数可能已自动连接）
            Connection conn = new Connection(host, port);

            // 2. 尝试调用可能的连接方法（无则忽略）
            invokeConnectionMethod(conn);
            log.info("创建新连接到: " + key );
            return conn;
        } catch (Exception e) {
            log.error("连接失败: host={}, port={}, error={}", host, port, e.getMessage());

            // 适配单参数构造函数，重新抛出异常
            throw new ConnectException("创建连接失败: " + key + " - " + e.getMessage());
        }
    }
    /**
     * 尝试调用连接方法
     * <p>
     * 兼容不同版本的GDSC客户端库，尝试调用可能的连接方法
     * 如果方法不存在或调用失败，忽略并继续执行
     * </p>
     * @param conn Connection对象
     */
    private void invokeConnectionMethod(Connection conn) {
        // 可能的连接方法列表
        String[] methodNames = {"connect", "open", "establishConnection"};

        for (String methodName : methodNames) {
            try {
                // 反射获取方法并调用
                java.lang.reflect.Method method = conn.getClass().getMethod(methodName);
                method.invoke(conn);
                log.debug("成功调用" + methodName + "()方法");
                return; // 成功则返回
            } catch (NoSuchMethodException e) {
                continue; // 方法不存在，尝试下一个
            } catch (Exception e) {
                log.warn("调用" + methodName + "()失败: " + e.getMessage());
                return; // 调用失败，返回
            }
        }

        log.debug("未找到连接方法，可能是构造函数自动连接");
    }

}
