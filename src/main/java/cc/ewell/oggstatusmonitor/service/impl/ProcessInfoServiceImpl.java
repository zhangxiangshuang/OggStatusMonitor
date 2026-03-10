package cc.ewell.oggstatusmonitor.service.impl;

import cc.ewell.oggstatusmonitor.core.OGGConnectionPool;
import cc.ewell.oggstatusmonitor.core.OGGProcessMonitor;
import cc.ewell.oggstatusmonitor.entity.MGRInfo;
import cc.ewell.oggstatusmonitor.entity.ProcessInfo;
import cc.ewell.oggstatusmonitor.mapper.ProcessInfoMapper;
import cc.ewell.oggstatusmonitor.service.MGRInfoService;
import cc.ewell.oggstatusmonitor.service.OggAlarmService;
import cc.ewell.oggstatusmonitor.service.ProcessInfoService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.goldengate.gdsc.server.net.ggsci.Connection;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;


@Slf4j
@Service
public class ProcessInfoServiceImpl extends ServiceImpl<ProcessInfoMapper, ProcessInfo> implements ProcessInfoService {

    // 状态常量
    public static final String STATUS_RUNNING = "RUNNING";
    public static final String STATUS_ABENDED = "ABENDED";
    public static final String STATUS_STOPPED = "STOPPED";
    @Value("${ogg.alarm.enable}")
    private  Boolean isSmsEnabled ;

    @Autowired
    private MGRInfoService mgrService;
    @Autowired
    private OGGProcessMonitor processMonitor;

    @Autowired
    private OggAlarmService oggAlarmService;
    /**
     * 初始化指定MGR的进程信息
     * <p>
     * 根据MGR ID获取并初始化对应OGG实例的进程信息，将结果保存到数据库
     * </p>
     * @param mgrId MGR服务器ID
     * @return List<ProcessInfo> 进程信息列表
     */
    @Transactional
    @CacheEvict(value = "processInfo", allEntries = true)
    @Override
    public List<ProcessInfo> initProcessInfoByMgrId(String mgrId) {
        List<ProcessInfo> processInfoList = new ArrayList<>();
        MGRInfo mgrInfo = mgrService.getById(mgrId);
        if (mgrInfo == null) {
            log.warn("MGR信息不存在，mgrId: {}", mgrId);
            return new ArrayList<>();
        }
        if (mgrInfo.getInitedFlag()){
            log.warn("MGR信息已初始化，请勿重复初始化");
            throw new RuntimeException("MGR信息已初始化,请使用更新接口更新mgr信息");
        }else {
            processInfoList = processMonitor.getProcessInfo(mgrInfo);
            log.info("开始向数据库中插入，进程数量: {}", processInfoList.size());
            if (!processInfoList.isEmpty()) {
                saveBatch(processInfoList);
                log.info("向数据库中插入完成");
                mgrInfo.setInitedFlag(true);
                mgrService.updateById(mgrInfo);
            }
        }
        return processInfoList;
    }

/*    @Override
    public List<ProcessInfo> initProcessAllInfo() {
        log.info("开始初始化所有进程信息");
        List<MGRInfo> initFiledMgrs = new ArrayList<>();
        mgrService.list().forEach(mgrInfo -> {
            try {
                initProcessInfo(mgrInfo.getId());
            }catch (Exception e)
                {
                    log.error("初始化进程信息失败：{}", e.getMessage());
                    initFiledMgrs.add(mgrInfo);
                    e.printStackTrace();
                }

        });
        return list();
    }
    */

    /**
     * 初始化所有MGR的进程信息
     * <p>
     * 获取并初始化所有OGG实例的进程信息，返回成功和失败的MGR列表
     * </p>
     * @return Map<String, Object> 包含成功和失败MGR列表的映射
     */
    @CacheEvict(value = "processInfo", allEntries = true)
    @Override
    public Map<String, Object> initProcessAllInfo() {
        List<MGRInfo> mgrInfos = mgrService.list();
        List<MGRInfo> successMgrIds = new ArrayList<>();
        List<MGRInfo> failedMgrIds = new ArrayList<>();
        List<MGRInfo> alreadyInitMgrIds = new ArrayList<>();

        for (MGRInfo mgrInfo : mgrInfos) {
            if (mgrInfo.getInitedFlag()) {
                log.info("MGRInfo 之前已完成初始化，现跳过，mgrInfo: {}", mgrInfo);
                alreadyInitMgrIds.add(mgrInfo);
                continue;
            }
            try {
                initProcessInfoByMgrId(mgrInfo.getId());
                successMgrIds.add(mgrInfo);
            } catch (Exception e) {
                log.error("初始化 MGRInfo 失败，mgrInfo: {}, 错误信息: {}", mgrInfo, e.getMessage(), e);
                failedMgrIds.add(mgrInfo);
            }
        }

        Map<String, Object> result = new HashMap<>();
        result.put("initMgrinfo-success", successMgrIds);
        result.put("initMgrinfo-failed", failedMgrIds);
        result.put("initMgrinfo-alreadyInit", alreadyInitMgrIds);
        //result.put("allProcesses", list());
        return result;
    }


    /**
     * 更新指定 MGR 的进程状态
     * <p>
     * 根据 MGR ID 同步 OGG 实例的进程信息到数据库，采用增量更新策略：
     * 1. 新增：OGG 中存在但数据库中不存在的进程
     * 2. 更新：进程名匹配的现有记录
     * 3. 标记删除：数据库中存在但 OGG 中已消失的进程（设置为禁用和 UNKNOWN 状态）
     * </p>
     * @param mgrId MGR 服务器 ID
     * @return Map<String, Object> 包含新增、更新和删除的进程列表
     */
    @Transactional
    @CacheEvict(value = "processInfo", allEntries = true)
    @Override
    public Map<String, Object> updateByMgrId(String mgrId) {
        MGRInfo mgrInfo = mgrService.getById(mgrId);
        Map<String, Object> result = new HashMap<>();
        if (mgrInfo == null) {
            log.error("MGR 信息不存在，mgrId: {}", mgrId);
            throw new RuntimeException("MGR 信息不存在");
        }
        if (!mgrInfo.getInitedFlag()){
            log.warn("MGR信息未初始化，请先初始化");
            throw new RuntimeException("MGR信息未初始化,请使用初始化接口初始化mgr信息");
        }


        List<ProcessInfo> processInfoList = new ArrayList<>();
        try {

            processInfoList = processMonitor.getProcessInfo(mgrInfo);
            // 先判断是否为空再访问 size()
            if (processInfoList == null) {
                log.warn("获取到的进程列表为 null，mgrId: {}", mgrId);
            } else {
                log.info("获取最新进程信息，进程数量：{}", processInfoList.size());
            }
        } catch (Exception e) {
            log.error("获取最新进程信息失败，mgrId: {}, 错误：{}", mgrId, e.getMessage(), e);
            // 发送连接失败告警
            if (isSmsEnabled) {
                String content = String.format(
                        "【OGG 连接失败告警】%s系统的MGR管理进程连接失败，IP：%s，端口：%s，请进行检查处理。",
                        mgrInfo.getName(), mgrInfo.getIp(), mgrInfo.getPort(), e.getMessage()
                );
                oggAlarmService.sendAbnormalAlarm(mgrId, "MGR", content);
            }
            // 返回空结果，不抛异常，避免影响批量任务
            return result;
        }

        if (processInfoList.isEmpty() && isSmsEnabled){
            String content = String.format(
                    "【OGG 异常告警】%s系统的 MGR 管理进程返回空列表，IP：%s，端口：%s，请进行检查处理。",
                    mgrInfo.getName(), mgrInfo.getIp(), mgrInfo.getPort()
            );
            log.info("开始发送告警信息{}", content);
            oggAlarmService.sendAbnormalAlarm(mgrId, "MGR", content);
        } else if (!processInfoList.isEmpty()) {

        /*List<ProcessInfo> processInfoList = processMonitor.getProcessInfo(mgrInfo);
        log.info("获取最新进程信息，进程数量：{}", processInfoList.size());
        if (processInfoList.isEmpty()&& isSmsEnabled){
            String content = String.format(
                    "【OGG异常告警】%s系统的mgr管理进程链接失败或者异常，ip：%s，端口：%s，请进行检查。",
                    mgrInfo.getName(), mgrInfo.getIp(), mgrInfo.getPort()
            );
            log.info("开始发送告警信息{}",content);
            oggAlarmService.sendAbnormalAlarm(mgrId,"MGR",content);
        }
        else  {*/
            // 查询数据库现有记录，构建进程名到对象的映射
            List<ProcessInfo> existingProcesses = lambdaQuery()
                    .eq(ProcessInfo::getMgrId, mgrId)
                    .list();

            Map<String, ProcessInfo> existingProcessMap = new HashMap<>();
            for (ProcessInfo existing : existingProcesses) {
                existingProcessMap.put(existing.getProcessName(), existing);
            }

            // 分离需要更新和新增的记录
            List<ProcessInfo> toUpdate = new ArrayList<>();
            List<ProcessInfo> toSave = new ArrayList<>();

            for (ProcessInfo processInfo : processInfoList) {
                ProcessInfo existing = existingProcessMap.get(processInfo.getProcessName());
                if (existing != null) {
                    // 存在则更新，使用数据库中的 ID
                    processInfo.setId(existing.getId());
                    toUpdate.add(processInfo);
                    if(existing.isEnabledFlag()&&!processInfo.getProcessStatus().equals(existing.getProcessStatus()) && isSmsEnabled){
                        if (STATUS_ABENDED.equals(processInfo.getProcessStatus()))
                        {
                            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
                            String currentTime = sdf.format(new Date());
                            String content = String.format(
                                    "【OGG异常告警】时间：%s，%s系统的%s进程：%s，状态：%s，IP：%s,，请进行检查。",currentTime,
                                    mgrInfo.getName(),processInfo.getProcessType(),processInfo.getProcessName(),processInfo.getProcessStatus(),mgrInfo.getIp()
                            );
                            oggAlarmService.sendAbnormalAlarm(mgrId,processInfo.getProcessName(),content);
                        }
                        if (STATUS_RUNNING.equals(processInfo.getProcessStatus())&&!STATUS_STOPPED.equals(existing.getProcessStatus()))
                        {
                            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
                            String currentTime = sdf.format(new Date());
                            String content = String.format(
                                    "【OGG恢复告警】时间：%s，%s系统的%s进程：%s，已恢复为RUNNING状态！",currentTime,
                                    mgrInfo.getName(),processInfo.getProcessType(),processInfo.getProcessName(),processInfo.getProcessStatus(),mgrInfo.getIp()
                            );
                            oggAlarmService.sendRecoverAlarm(mgrId,processInfo.getProcessName(),content);
                        }
                    }
                    // 从映射中移除，剩余的即为需要标记删除的
                    existingProcessMap.remove(processInfo.getProcessName());
                } else {
                    // 不存在则新增
                    toSave.add(processInfo);
                }
            }

            // 剩余的是数据库中已存在但 OGG 中已消失的进程，标记为禁用
            List<ProcessInfo> toDisable = new ArrayList<>();
            for (ProcessInfo processInfo : existingProcessMap.values()) {
                processInfo.setEnabledFlag(false);
                processInfo.setProcessStatus("UNKNOWN");
                toDisable.add(processInfo);
                log.info("标记进程为禁用状态，进程名：{}", processInfo.getProcessName());
            }

            // 批量操作
            if (!toUpdate.isEmpty()) {
                updateBatchById(toUpdate);
                log.info("批量更新进程信息，数量：{}", toUpdate.size());
            }
            if (!toSave.isEmpty()) {
                saveBatch(toSave);
                log.info("批量新增进程信息，数量：{}", toSave.size());
            }
            if (!toDisable.isEmpty()) {
                updateBatchById(toDisable);
                log.info("批量禁用进程信息，数量：{}", toDisable.size());
            }

            result.put("updateProcesses", toUpdate);
            result.put("newSaveProcesses", toSave);
            result.put("disableProcesses", toDisable);
        }

        return result;
    }

    /**
     * 更新所有进程状态
     * <p>
     * 更新所有启用状态的OGG实例的进程状态
     * </p>
     */

    @CacheEvict(value = "processInfo", allEntries = true)
    @Override
    public Map<String, Object> updateAllProcessStatus() {
        List<MGRInfo> mgrInfos = mgrService.list();
        log.info("开始更新所有启用和初始化后的 OGG 实例的进程状态，实例数量：{}", mgrInfos.size());

        // 过滤出启用和初始化的 MGR
        List<MGRInfo> enabledMgrs = mgrInfos.stream()
            .filter(MGRInfo::getEnabledFlag).filter(MGRInfo::getInitedFlag)
            .collect(Collectors.toList());
        log.info("已启用和初始化的 MGR 数量：{}", enabledMgrs.size());
        log.info("已启用和初始化的 MGR 列表：{}", enabledMgrs);
        // 并发异步处理每个 MGR
        List<CompletableFuture<Map<String, Object>>> futures = enabledMgrs.stream()
            .map(mgrInfo -> CompletableFuture.supplyAsync(() -> {
                Map<String, Object> singleResult = new HashMap<>();
                String mgrName = mgrInfo.getName();
                try {
                    Map<String, Object> updateResult  = updateByMgrId(mgrInfo.getId());
                    log.info("更新 MGR 实例进程状态成功，mgrName:{},mgrId: {},IP:{}", mgrInfo.getName(),mgrInfo.getId(),mgrInfo.getIp());
                    singleResult.put("mgrName_"+mgrName, updateResult);
                } catch (Exception e) {
                    log.error("更新 MGR 实例进程状态失败，mgrName:{},mgrId: {},IP:{}, 错误：{}",
                            mgrInfo.getName(),mgrInfo.getId(),mgrInfo.getIp(), e.getMessage(), e);
                    singleResult.put("mgrName_"+mgrName, "更新 MGR 状态失败: " + e.getMessage());
                }
                return singleResult;
            }))
            .collect(Collectors.toList());

        // 等待所有任务完成
        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();



        Map<String, Object> finalResult = new HashMap<>();

        // 遍历所有异步任务的返回值，汇总到最终结果
        for (CompletableFuture<Map<String, Object>> future : futures) {
            Map<String, Object> singleResult = future.join(); // 获取单个任务结果
            finalResult.putAll(singleResult);

        }  log.info("所有启用的 OGG 实例进程状态更新完成");
        return finalResult;
    }
// ... existing code ...

    /*
    @Async
    @CacheEvict(value = "processInfo", allEntries = true)
    @Override
    public void updateAllProcessStatus() {
        List<MGRInfo> mgrInfos = mgrService.list();
        log.info("开始更新所有启用的OGG实例的进程状态，实例数量: {}", mgrInfos.size());
        for (MGRInfo mgrInfo : mgrInfos) {
            if (mgrInfo.getEnabledFlag()) {
                try {
                    updateByMgrId(mgrInfo.getId());
                    log.info("更新MGR实例进程状态成功，mgrId: {}", mgrInfo.getId());
                } catch (Exception e) {
                    log.error("更新MGR实例进程状态失败，mgrId: {}, 错误: {}", mgrInfo.getId(), e.getMessage(), e);
                }
            }
        }
        
        log.info("所有启用的OGG实例进程状态更新完成");
    }
*/
    /**
     * 获取进程参数信息
     * <p>
     * 根据进程ID获取进程的详细参数信息
     * </p>
     * @param processId 进程ID
     */
    @CacheEvict(value = "processInfo", allEntries = true)
    @Override
    public void getProcessParamInfo(String processId) {
        ProcessInfo processInfo = getById(processId);
        if (processInfo == null) {
            log.warn("进程信息不存在，processId: {}", processId);
            return;
        }
        
        MGRInfo mgrInfo = mgrService.getById(processInfo.getMgrId());
        if (mgrInfo == null) {
            log.warn("MGR信息不存在，mgrId: {}", processInfo.getMgrId());
            return;
        }
        
        OGGConnectionPool connectionPool = new OGGConnectionPool();
        Connection conn = null;
        try {
            conn = connectionPool.getConnection(mgrInfo.getIp(), mgrInfo.getPort());
            
            // 获取进程参数信息
            String paramInfo = processMonitor.getProcessParamInfo(conn, "VIEW PARAM " + processInfo.getProcessName());
            processInfo.setParamInfo(paramInfo);
            
            // 获取包含的表信息
            List<String> includeTables = processMonitor.getProcessIncludeTables(paramInfo);
            processInfo.setIncluedTables(String.join("；", includeTables));
            
            // 更新数据库
            updateById(processInfo);
            log.info("获取并更新进程参数信息成功，processId: {}", processId);
        } catch (Exception e) {
            log.error("获取进程参数信息失败，processId: {}, 错误: {}", processId, e.getMessage(), e);
        } finally {
            if (conn != null) {
                connectionPool.releaseConnection(mgrInfo.getIp(), mgrInfo.getPort());
            }
        }
    }
    
    /**
     * 获取所有进程列表
     * <p>
     * 获取系统中所有OGG进程的信息列表
     * </p>
     * @return List<ProcessInfo> 进程信息列表
     */
    @Override
    public List<ProcessInfo> list() {
        return super.list();
    }
}
