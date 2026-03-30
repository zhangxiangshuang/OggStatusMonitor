package cc.ewell.oggstatusmonitor.service.impl;

import cc.ewell.oggstatusmonitor.core.OGGConnectionPool;
import cc.ewell.oggstatusmonitor.core.OGGProcessMonitor;
import cc.ewell.oggstatusmonitor.entity.MGRInfo;
import cc.ewell.oggstatusmonitor.entity.ProcessInfo;
import cc.ewell.oggstatusmonitor.mapper.ProcessInfoMapper;
import cc.ewell.oggstatusmonitor.service.MGRInfoService;
import cc.ewell.oggstatusmonitor.service.OggAlarmService;
import cc.ewell.oggstatusmonitor.service.ProcessInfoService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.goldengate.gdsc.server.net.ggsci.ConnectException;
import com.goldengate.gdsc.server.net.ggsci.Connection;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * OGG 进程信息服务实现类
 * <p>
 * 负责 OGG 进程信息的初始化、状态更新、告警通知、参数获取等核心业务逻辑
 * </p>
 *
 * @author zhangxiangshuang
 * @date 2026/03/30
 */
@Slf4j
@Service
public class ProcessInfoServiceImpl extends ServiceImpl<ProcessInfoMapper, ProcessInfo> implements ProcessInfoService {

    // ====================== 常量定义 ======================
    /**
     * 进程运行状态
     */
    public static final String STATUS_RUNNING = "RUNNING";
    /**
     * 进程异常终止状态
     */
    public static final String STATUS_ABENDED = "ABENDED";
    /**
     * 进程停止状态
     */
    public static final String STATUS_STOPPED = "STOPPED";
    /**
     * 进程未知状态（进程已消失）
     */
    public static final String STATUS_UNKNOWN = "UNKNOWN";


    public static final String ALARM_TYPE_ABNORMAL = "异常";
    public static final String ALARM_TYPE_RECOVER = "恢复";
    /**
     * 线程安全的时间格式化工具
     */
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // ====================== 配置注入 ======================
    /**
     * 是否开启告警功能
     */
    @Value("${ogg.alarm.enable}")
    private Boolean isSmsEnabled;

    // ====================== 依赖注入 ======================
    /**
     * MGR 信息服务
     */
    @Autowired
    private MGRInfoService mgrService;

    /**
     * OGG 进程监控工具
     */
    @Autowired
    private OGGProcessMonitor processMonitor;

    /**
     * 告警服务
     */
    @Autowired
    private OggAlarmService oggAlarmService;

    /**
     * OGG 连接池（Spring 单例，已修复连接泄漏问题）
     */
    @Autowired
    private OGGConnectionPool connectionPool;

    /**
     * 异步任务线程池
     */
    @Autowired
    private ThreadPoolTaskExecutor oggMonitorExecutor;

    // ====================== 业务方法 ======================

    /**
     * 初始化指定 MGR 的进程信息
     * <p>
     * 1. 校验 MGR 信息是否存在 & 是否已初始化
     * 2. 从 OGG 获取该 MGR 下所有进程信息
     * 3. 批量保存到数据库，并标记 MGR 为已初始化
     * </p>
     *
     * @param mgrId MGR 服务器ID
     * @return 进程信息列表
     */
    @Transactional
    @CacheEvict(value = "processInfo", allEntries = true)
    @Override
    public List<ProcessInfo> initProcessInfoByMgrId(String mgrId) {
        // 1. 获取 MGR 信息
        MGRInfo mgrInfo = mgrService.getById(mgrId);
        if (mgrInfo == null) {
            log.warn("MGR 信息不存在，mgrId: {}", mgrId);
            return Collections.emptyList();
        }

        // 2. 防止重复初始化
        if (Boolean.TRUE.equals(mgrInfo.getInitedFlag())) {
            log.warn("MGR 已初始化，禁止重复操作，mgrId:{}", mgrId);
            throw new RuntimeException("MGR 已初始化，请使用更新接口");
        }

        // 3. 获取进程信息并入库
        List<ProcessInfo> processInfoList = processMonitor.getProcessInfo(mgrInfo);
        log.info("开始初始化进程信息，数量: {}", processInfoList.size());

        if (!processInfoList.isEmpty()) {
            saveBatch(processInfoList);
            // 标记为已初始化
            mgrInfo.setInitedFlag(true);
            mgrService.updateById(mgrInfo);
            log.info("MGR 进程初始化完成，mgrId:{}", mgrId);
        }

        return processInfoList;
    }

    /**
     * 初始化所有 MGR 进程信息
     * <p>
     * 批量初始化所有未初始化的 MGR 实例，返回成功/失败/已初始化列表
     * </p>
     *
     * @return 初始化结果集合
     */
    @CacheEvict(value = "processInfo", allEntries = true)
    @Override
    public Map<String, Object> initProcessAllInfo() {
        List<MGRInfo> mgrInfos = mgrService.list();
        List<MGRInfo> successList = new ArrayList<>();
        List<MGRInfo> failedList = new ArrayList<>();
        List<MGRInfo> alreadyInitList = new ArrayList<>();

        for (MGRInfo mgrInfo : mgrInfos) {
            if (Boolean.TRUE.equals(mgrInfo.getInitedFlag())) {
                alreadyInitList.add(mgrInfo);
                continue;
            }

            try {
                initProcessInfoByMgrId(mgrInfo.getId());
                successList.add(mgrInfo);
            } catch (Exception e) {
                log.error("MGR 初始化失败: {}", mgrInfo.getName(), e);
                failedList.add(mgrInfo);
            }
        }

        Map<String, Object> result = new HashMap<>(8);
        result.put("initMgrinfo-success", successList);
        result.put("initMgrinfo-failed", failedList);
        result.put("initMgrinfo-alreadyInit", alreadyInitList);
        return result;
    }

    /**
     * 更新指定 MGR 的进程状态
     * <p>
     * 增量同步策略：
     * 1. 存在则更新状态
     * 2. 不存在则新增
     * 3. 已消失则标记禁用 + UNKNOWN 状态
     * 4. 状态变化自动触发告警
     * </p>
     *
     * @param mgrId MGR ID
     * @return 更新结果（新增/更新/禁用）
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "processInfo", allEntries = true)
    @Override
    public Map<String, Object> updateByMgrId(String mgrId) {
        Map<String, Object> result = new HashMap<>(8);
        // 1. 基础校验
        MGRInfo mgrInfo = mgrService.getById(mgrId);
        if (mgrInfo == null) {
            log.error("MGR 不存在，mgrId:{}", mgrId);
            throw new RuntimeException("MGR 信息不存在");
        }
        if (Boolean.FALSE.equals(mgrInfo.getInitedFlag())) {
            log.warn("MGR 未初始化，请先初始化，mgrId:{}", mgrId);
            throw new RuntimeException("MGR 未初始化，请先执行初始化");
        }

        // 2. 获取最新进程信息
        List<ProcessInfo> currentProcessList;
        try {
            currentProcessList = processMonitor.getProcessInfo(mgrInfo);
            log.info("获取 OGG 最新进程，数量:{}", currentProcessList == null ? 0 : currentProcessList.size());
            if (STATUS_UNKNOWN.equals(mgrInfo.getStatus())){
                sendConnectionAlarm(mgrInfo,ALARM_TYPE_RECOVER);
                mgrInfo.setStatus(STATUS_RUNNING);
                mgrService.updateById(mgrInfo);
            }
        } catch (Exception e) {
            log.error("获取 OGG 进程失败，mgr:{}", mgrInfo.getName(), e);
            mgrInfo.setStatus(STATUS_UNKNOWN);
            mgrService.updateById(mgrInfo);
            sendConnectionAlarm(mgrInfo,ALARM_TYPE_ABNORMAL);
            return result;
        }

        // 3. 空列表告警
        if (currentProcessList == null || currentProcessList.isEmpty()) {
            sendEmptyProcessAlarm(mgrInfo);
            return result;
        }

        // 4. 构建数据库现有进程映射
        List<ProcessInfo> dbProcessList = lambdaQuery().eq(ProcessInfo::getMgrId, mgrId).list();
        Map<String, ProcessInfo> dbProcessMap = dbProcessList.stream()
                .collect(Collectors.toMap(ProcessInfo::getProcessName, p -> p, (oldVal, newVal) -> oldVal));

        List<ProcessInfo> toUpdate = new ArrayList<>();
        List<ProcessInfo> toSave = new ArrayList<>();

        // 5. 对比并分类
        for (ProcessInfo current : currentProcessList) {
            ProcessInfo dbProcess = dbProcessMap.get(current.getProcessName());
            if (dbProcess != null) {
                // 更新：使用数据库ID
                current.setId(dbProcess.getId());
                toUpdate.add(current);
                // 状态变化告警
                handleProcessStatusAlarm(dbProcess, current, mgrInfo);
                // 从map移除，剩余即为消失的进程
                dbProcessMap.remove(current.getProcessName());
            } else {
                // 新增
                toSave.add(current);
            }
        }

        // 6. 标记消失的进程为禁用
        List<ProcessInfo> toDisable = new ArrayList<>(dbProcessMap.values());

        for( ProcessInfo p: toDisable){
            if (p.isEnabledFlag()){
                p.setEnabledFlag(false);
                p.setProcessStatus(STATUS_UNKNOWN);
                String nowTime = LocalDateTime.now().format(DATE_FORMATTER);
                String content = String.format("【OGG 异常告警】时间:%s，系统:%s，IP:%s，进程:%s，状态:%s，已禁用并取消监控，请检查进程是否正常。",
                        nowTime, mgrInfo.getName(), mgrInfo.getIp(),p.getProcessName(), STATUS_UNKNOWN);
                oggAlarmService.sendAbnormalAlarm(mgrInfo.getId(), p.getProcessName(), content);
                log.info("标记进程为禁用状态，进程名：{}", p.getProcessName());
            }else {
                log.warn("进程已禁用，跳过处理，进程:{}", p.getProcessName());
            }
        }

        // 7. 批量执行数据库操作
        executeBatchOperations(toUpdate, toSave, toDisable);

        result.put("updateProcesses", toUpdate);
        result.put("newSaveProcesses", toSave);
        result.put("disableProcesses", toDisable);
        return result;
    }

    /**
     * 并发更新所有 MGR 进程状态
     * <p>
     * 只处理【已启用 + 已初始化】的 MGR
     * 使用线程池异步执行，提升大批量实例更新效率
     * </p>
     *
     * @return 所有实例更新结果
     */
    @CacheEvict(value = "processInfo", allEntries = true)
    @Override
    public Map<String, Object> updateAllProcessStatus() {
        // 过滤：已启用 + 已初始化
        List<MGRInfo> enabledMgrList = mgrService.list().stream()
                .filter(MGRInfo::getEnabledFlag)
                .filter(MGRInfo::getInitedFlag)
                .collect(Collectors.toList());

        log.info("批量更新进程状态，待更新 MGR 数量:{}", enabledMgrList.size());
        Map<String, Object> finalResult = new HashMap<>(8);

        if (enabledMgrList.isEmpty()) {
            return finalResult;
        }

        // 异步并发执行
        List<CompletableFuture<Map<String, Object>>> futureList = enabledMgrList.stream()
                .map(mgr -> CompletableFuture.supplyAsync(() -> {
                    Map<String, Object> map = new HashMap<>(1);
                    try {
                        map.put(mgr.getName(), updateByMgrId(mgr.getId()));
                        log.info("更新完成：{}", mgr.getName());
                    } catch (Exception e) {
                        log.error("更新失败：{}", mgr.getName(), e);
                        map.put(mgr.getName(), "更新失败：" + e.getMessage());
                    }
                    return map;
                }, oggMonitorExecutor))
                .collect(Collectors.toList());

        // 等待全部完成
        CompletableFuture.allOf(futureList.toArray(new CompletableFuture[0])).join();

        // 汇总结果
        futureList.forEach(future -> finalResult.putAll(future.join()));
        log.info("所有 OGG 实例状态更新完成");
        return finalResult;
    }

    /**
     * 获取并更新进程参数信息
     * <p>
     * 从 OGG 获取进程参数文件内容，解析关联表，更新到数据库
     * 使用连接池保证连接复用，避免连接泄漏
     * </p>
     *
     * @param processId 进程ID
     */
    @Override
    public void getProcessParamInfo(String processId) {
        // 1. 校验进程是否存在
        ProcessInfo processInfo = getById(processId);
        if (processInfo == null) {
            log.warn("进程不存在，processId:{}", processId);
            return;
        }

        // 2. 校验 MGR 是否存在
        MGRInfo mgrInfo = mgrService.getById(processInfo.getMgrId());
        if (mgrInfo == null) {
            log.warn("MGR 不存在，mgrId:{}", processInfo.getMgrId());
            return;
        }

        Connection conn = null;
        try {
            // 3. 获取连接并查询参数
            conn = connectionPool.getConnection(mgrInfo.getIp(), mgrInfo.getPort());
            String paramInfo = processMonitor.getProcessParamInfo(conn, "VIEW PARAM " + processInfo.getProcessName());
            processInfo.setParamInfo(paramInfo);

            // 4. 解析关联表名
            List<String> includeTables = processMonitor.getProcessIncludeTables(paramInfo);
            processInfo.setIncluedTables(String.join("；", includeTables));

            // 5. 更新数据库
            updateById(processInfo);
            log.info("进程参数更新成功，processId:{}", processId);
        } catch (Exception e) {
            log.error("获取进程参数失败，processId:{}", processId, e);
        } finally {
            // 6. 归还连接到连接池
            if (conn != null) {
                connectionPool.releaseConnection(mgrInfo.getIp(), mgrInfo.getPort());
            }
        }
    }

    // ====================== 私有工具方法 ======================

    /**
     * 发送 MGR 连接失败告警
     */
    private void sendConnectionAlarm(MGRInfo mgr, String alarmType) {
        if (Boolean.TRUE.equals(isSmsEnabled)) {
            if( ALARM_TYPE_ABNORMAL.equals(alarmType)){
            String content = String.format("【OGG 连接失败告警】时间:%s，系统:%s，MGR 连接异常，IP:%s 端口:%s",
                    LocalDateTime.now().format(DATE_FORMATTER),mgr.getName(), mgr.getIp(), mgr.getPort());
            oggAlarmService.sendAbnormalAlarm(mgr.getId(), "MGR", content);
            } else{
                String content = String.format("【OGG 连接恢复告警】时间:%s，系统:%s，MGR 连接恢复，IP:%s 端口:%s",
                        LocalDateTime.now().format(DATE_FORMATTER),mgr.getName(), mgr.getIp(), mgr.getPort());
                oggAlarmService.sendRecoverAlarm(mgr.getId(), "MGR", content);
            }

        }
    }

    /**
     * 发送 MGR 返回空进程列表告警
     */
    private void sendEmptyProcessAlarm(MGRInfo mgr) {
        if (Boolean.TRUE.equals(isSmsEnabled)) {
            String content = String.format("【OGG 异常告警】时间:%s，系统:%s，MGR 未返回任何进程信息，IP:%s 端口:%s",
                    LocalDateTime.now().format(DATE_FORMATTER),mgr.getName(), mgr.getIp(), mgr.getPort());
            oggAlarmService.sendAbnormalAlarm(mgr.getId(), "MGR", content);
        }
    }

    /**
     * 处理进程状态变化告警
     * <p>
     * 1. ABENDED：异常告警
     * 2. RUNNING(非手动停止)：恢复告警
     * </p>
     */
    private void handleProcessStatusAlarm(ProcessInfo oldProcess, ProcessInfo newProcess, MGRInfo mgr) {
        // 未开启告警 或 进程未启用，不发送
        if (!Boolean.TRUE.equals(isSmsEnabled) || !oldProcess.isEnabledFlag()) {
            return;
        }

        String nowTime = LocalDateTime.now().format(DATE_FORMATTER);
        String processName = newProcess.getProcessName();
        String newStatus = newProcess.getProcessStatus();
        String oldStatus = oldProcess.getProcessStatus();

        // 进程异常
        if (STATUS_ABENDED.equals(newStatus)) {
            String content = String.format("【OGG 异常告警】时间:%s，系统:%s，IP:%s，进程:%s，状态:%s，报错内容:%s，请进行检查处理。",
                    nowTime, mgr.getName(), mgr.getIp(), processName, newStatus,getProcessError(processName, mgr) );
            oggAlarmService.sendAbnormalAlarm(mgr.getId(), processName, content);
        }

        // 进程恢复（排除正常 STOPPED 后启动）
        if (STATUS_RUNNING.equals(newStatus)  && STATUS_ABENDED.equals(oldStatus)) {
            String content = String.format("【OGG 恢复告警】时间:%s，系统:%s，IP:%s，进程:%s，状态:%s，已恢复运行，请知悉。",
                    nowTime, mgr.getName(), mgr.getIp(), processName, newStatus);
            oggAlarmService.sendRecoverAlarm(mgr.getId(), processName, content);
        }
    }

    /**
     * 统一执行批量数据库操作
     */
    private void executeBatchOperations(List<ProcessInfo> updateList,
                                        List<ProcessInfo> saveList,
                                        List<ProcessInfo> disableList) {
        if (!updateList.isEmpty()) {
            updateBatchById(updateList);
            log.info("批量更新进程:{} 条", updateList.size());
        }
        if (!saveList.isEmpty()) {
            saveBatch(saveList);
            log.info("批量新增进程:{} 条", saveList.size());
        }
        if (!disableList.isEmpty()) {
            updateBatchById(disableList);
            log.info("批量禁用进程:{} 条", disableList.size());
        }
    }

    /**
     * 查询所有进程信息
     */
    @Override
    public List<ProcessInfo> list() {
        return super.list();
    }



    private String getProcessError( String processName, MGRInfo mgrInfo){

        Connection conn = null;
        try {
            conn=connectionPool.getConnection(mgrInfo.getIp(), mgrInfo.getPort());
            String reportInfo = processMonitor.getProcessParamInfo(conn, "VIEW REPORT " + processName);

            if (reportInfo == null || reportInfo.isEmpty()) {
                return "";
            }
            String[] lines = reportInfo.split("\\r?\\n");
            for (String line : lines) {
                // 匹配 OGG 典型错误关键词
                if (line.contains("ERROR")) {
                    // 只返回精简的关键信息，去除多余空格
                    return line.trim();
                }
            }
            return "";
        } catch (ConnectException e) {
            log.error("获取进程错误信息失败，processName:{}", processName, e);
            return "";
        }finally {
            // 6. 归还连接到连接池
            if (conn != null) {
                connectionPool.releaseConnection(mgrInfo.getIp(), mgrInfo.getPort());
            }
        }
    }
}