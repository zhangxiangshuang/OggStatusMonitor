package cc.ewell.oggstatusmonitor.core;

import cc.ewell.oggstatusmonitor.entity.MGRInfo;
import cc.ewell.oggstatusmonitor.entity.ProcessInfo;
import com.goldengate.gdsc.server.net.ggsci.ConnectException;
import com.goldengate.gdsc.server.net.ggsci.Connection;
import com.goldengate.gdsc.server.net.ggsci.Response;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
@Slf4j
public class OGGProcessMonitor {
    /**
     * INFO ALL命令，用于获取所有OGG进程的状态信息
     */
    private static final String INFO_ALL_CMD = "INFO ALL";

    /**
     * INFO MGR命令，用于获取OGG Manager进程的状态信息
     */
    private static final String INFO_MGR_CMD = "INFO MGR";

    @Autowired
    private OGGConnectionPool connectionPool;

    public List<ProcessInfo> getProcessInfo(MGRInfo mgrInfo) {
        List<ProcessInfo> processList = new ArrayList<>();

        log.info("开始获取OGG进程信息");
        Connection conn = null;

        try {
            // 创建OGG连接
            conn = connectionPool.getConnection(mgrInfo.getIp(), mgrInfo.getPort());

            // 采集MANAGER进程状态
            processList.add(getManagerStatus(conn, mgrInfo));
            // 采集EXTRACT/REPLICAT进程状态
            processList.addAll(getProcessStatus(conn, mgrInfo));

            return processList;
        } catch (ConnectException e) {
            log.error("连接失败: {}", e.getMessage());
            throw new RuntimeException("连接OGG服务器失败: " + e.getMessage(), e);

        } catch (Exception e) {
            log.error("获取OGG进程信息失败: {}", e.getMessage());
            throw new RuntimeException("获取OGG进程信息失败: " + e.getMessage(), e);
        } finally {
            // 归还连接到池中
            if (conn != null) {
                connectionPool.releaseConnection(mgrInfo.getIp(), mgrInfo.getPort());
            }
        }
    }



    /**
     * 获取MANAGER进程状态
     * <p>
     * 执行INFO MGR命令，获取MANAGER进程的状态
     * </p>
     * @param conn OGG连接对象
     * @param  mgrInfo OGG实例配置信息
     * @return OGGProcess MANAGER进程状态
     * @throws Exception 当执行命令失败时抛出
     */
    public ProcessInfo getManagerStatus(Connection conn, MGRInfo mgrInfo) throws Exception {
        // 执行INFO MGR命令
        Response response = conn.ggsciCmd(INFO_MGR_CMD);
        log.info("执行INFO MGR命令的输出: " + response.getReply());
        ProcessInfo managerProcess = new ProcessInfo();
        // 检查命令执行结果
        if (response.getStatus() == Response.CMD_STATUS_SUCCESS) {
            // 根据响应内容判断MANAGER状态
            String status = response.getReply().contains("running") ? "RUNNING" : "STOPPED";
            managerProcess.setProcessStatus(status);
            managerProcess.setMgrId(mgrInfo.getId());
            managerProcess.setProcessName("MGR");
            managerProcess.setProcessType("MANAGER");
            managerProcess.setEnabledFlag(true);
            managerProcess.setParamInfo(getProcessParamInfo(conn, "VIEW PARAM MGR"));
        } else {
            // 命令执行失败，状态设为UNKNOWN
            managerProcess.setProcessType("UNKNOWN");
        }
        //log.info("MANAGER进程信息: " + managerProcess);
        return managerProcess;
    }

    /**
     * 解析INFO ALL命令输出，获取进程状态
     * <p>
     * 执行INFO ALL命令，解析命令输出，获取所有EXTRACT和REPLICAT进程的状态
     * </p>
     * @param conn OGG连接对象
     * @param mgrInfo OGG实例配置信息
     * @return List<OGGProcess> 进程状态列表，包含所有EXTRACT和REPLICAT进程的状态
     * @throws Exception 当执行命令失败时抛出
     */
    public List<ProcessInfo> getProcessStatus(Connection conn, MGRInfo mgrInfo) throws Exception {
        List<ProcessInfo> processes = new ArrayList<>();
        // 执行INFO ALL命令
        Response response = conn.ggsciCmd(INFO_ALL_CMD);

        // 检查命令执行结果
        if (response.getStatus() != Response.CMD_STATUS_SUCCESS) {
            log.warn("INFO ALL执行失败，状态码: " + response.getStatus());
            return processes;
        }

        // 按行分割命令输出
        String[] lines = response.getReply().split("\n");
        boolean startParse = false;

        // 遍历每一行，解析进程状态
        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty()) continue;

            // 定位表头行，表头行包含"Program"和"Status"
            if (line.contains("Program") && line.contains("Status")) {
                startParse = true;
                continue;
            }

            // 开始解析数据行
            if (startParse) {
                // 按空白字符分割行，获取列数据
                String[] columns = line.split("\\s+");
                if (columns.length < 3) {
                    log.debug("跳过无效行: " + line);
                    continue;
                }

                // 获取进程类型，只处理EXTRACT和REPLICAT类型
                String processType = columns[0].toUpperCase();
                if (!"EXTRACT".equals(processType) && !"REPLICAT".equals(processType)) {
                    continue;
                }
                ProcessInfo process = new ProcessInfo();
                process.setProcessType(columns[0]);
                process.setProcessStatus(columns[1]);
                process.setProcessName(columns[2]);
                process.setMgrId(mgrInfo.getId());
                process.setEnabledFlag( true);
               // process.setParamInfo(getProcessParamInfo(conn, "VIEW PARAM " + process.getProcessName() ));
               // process.setIncluedTables(String.join("；", getProcessIncludeTables(process.getParamInfo()))); // 保存表名列表
                processes.add(process);
               // log.info("进程信息: " + process);
            }
        }

        return processes;
    }

    public String getProcessParamInfo(Connection conn, String param){
        try {
            Response response = conn.ggsciCmd(param);
            // 分批读取响应数据
            String reply = response.getReply();
            // 如果数据量大，考虑分块处理
            if (reply != null && reply.length() > 10000) {
                // 分批处理逻辑
                return processLargeResponse(reply);
            }
            return reply;
        } catch (ConnectException e) {
            log.error("连接失败: {}", e.getMessage());
            throw new RuntimeException("获取进程参数信息失败: " + e.getMessage(), e);
        }
    }
    private String processLargeResponse(String largeData) {
        StringBuilder result = new StringBuilder();
        int chunkSize = 5000; // 每次处理的字符数

        for (int i = 0; i < largeData.length(); i += chunkSize) {
            int end = Math.min(i + chunkSize, largeData.length());
            String chunk = largeData.substring(i, end);
            // 对每个分块进行处理（如解析、过滤等）
            result.append(chunk);
        }

        return result.toString();
    }
    /**
     * 从进程参数信息中提取包含的表名
     * <p>
     * 解析VIEW PARAM命令返回的配置信息，提取TABLE或MAP语句中的表名
     * </p>
     * @param paramInfo 进程参数信息
     * @return List<String> 包含的表名列表
     */
    public List<String> getProcessIncludeTables(String paramInfo) {
        List<String> tables = new ArrayList<>();
        if (paramInfo == null || paramInfo.isEmpty()) {
            return tables;
        }

        // 将参数信息转换为大写
        String upperParamInfo = paramInfo.toUpperCase();

        // 使用正则表达式匹配TABLE或MAP语句中的表名（适配大写）
        Pattern pattern = Pattern.compile("TABLE\\s+(\\w+\\.\\w+)|MAP\\s+(\\w+\\.\\w+)");
        Matcher matcher = pattern.matcher(upperParamInfo);

        while (matcher.find()) {
            // 提取第一个捕获组（TABLE）或第二个捕获组（MAP）
            String table = matcher.group(1) != null ? matcher.group(1) : matcher.group(2);
            if (table != null) {
                tables.add(table);
            }
        }

        return tables;
    }

}
