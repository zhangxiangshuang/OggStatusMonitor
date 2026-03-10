package cc.ewell.oggstatusmonitor.service;


import cc.ewell.oggstatusmonitor.entity.OggAlarmLatestSend;
import cc.ewell.oggstatusmonitor.entity.OggAlarmRetry;
import cc.ewell.oggstatusmonitor.entity.OggAlarmSendHistory;
import cc.ewell.oggstatusmonitor.mapper.OggAlarmLatestSendMapper;
import cc.ewell.oggstatusmonitor.mapper.OggAlarmRetryMapper;
import cc.ewell.oggstatusmonitor.mapper.OggAlarmSendHistoryMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import java.util.*;


/**
 * OGG告警核心服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OggAlarmService {

    // 告警类型
    public static final String ALARM_TYPE_ABNORMAL = "异常";
    public static final String ALARM_TYPE_RECOVER = "恢复";


    // 内存缓存：存储上一轮进程状态（key: mgrId_processName, value: processStatus）
   // private final Map<String, String> lastProcessStatusCache = new ConcurrentHashMap<>();

    private final OggAlarmSendHistoryMapper sendHistoryMapper;
    private final OggAlarmLatestSendMapper latestSendMapper;
    private final OggAlarmRetryMapper alarmRetryMapper;
    private final SmsUniversalService messageSender;

    @Value("${ogg.alarm.interval-seconds}")
    private int alarmInterval;

    @Value("${ogg.alarm.max-retry}")
    private int maxRetry;

    /**
     * 异常告警发送
     */
    public boolean sendAbnormalAlarm(String mgrId, String processName, String content) {
        return doSendAlarm(mgrId, processName, content, ALARM_TYPE_ABNORMAL);
    }

    /**
     * 恢复告警发送
     */
    public boolean sendRecoverAlarm(String mgrId, String processName, String content) {
        return doSendAlarm(mgrId, processName, content, ALARM_TYPE_RECOVER);
    }

    /**
     * 获取进程上一次状态（从内存缓存读取）
     */
 /*   public String getLastStatus(String mgrId, String processName) {
        String cacheKey = mgrId + "_" + processName;
        return lastProcessStatusCache.getOrDefault(cacheKey, "UNKNOWN");
    }
*/
    /**
     * 更新进程状态到内存缓存（替代原状态表）
     */
/*
    public void updateProcessStatusCache(List<ProcessInfo> processList) {
        if (CollectionUtils.isEmpty(processList)) {
            return;
        }
        // 清空过期缓存（可选：防止缓存无限增大）
        Set<String> currentKeys = new HashSet<>();
        for (ProcessInfo process : processList) {
            String cacheKey = process.getMgrId() + "_" + process.getProcessName();
            currentKeys.add(cacheKey);
            lastProcessStatusCache.put(cacheKey, process.getProcessStatus());
        }
        // 删除缓存中不存在的进程（已禁用/删除的）
        lastProcessStatusCache.keySet().removeIf(key -> !currentKeys.contains(key));
    }
*/

    /**
     * 重试待发送消息
     */
  public void retryAlarm() {
      LambdaQueryWrapper<OggAlarmRetry> wrapper = new LambdaQueryWrapper<>();
      wrapper.lt(OggAlarmRetry::getRetryCount, this.maxRetry)
              .orderByAsc(OggAlarmRetry::getId)
              .last("FETCH FIRST 20 ROWS ONLY");
        List<OggAlarmRetry> retryList = alarmRetryMapper.selectList(wrapper);
        for (OggAlarmRetry retry : retryList) {
            try {
                boolean sendSuccess = (boolean) messageSender.sendMsg(retry.getAlarmContent()).get("sendSuccess");
                if (sendSuccess) {
                    alarmRetryMapper.deleteById(retry.getId());
                    saveSendRecord(retry.getMgrId(), retry.getProcessName(), retry.getAlarmContent(),retry.getAlarmType(), retry.getSendUsers());
                } else {
                    retry.setRetryCount(retry.getRetryCount() + 1);
                    retry.setLastRetryTime(new Date());
                    alarmRetryMapper.updateById(retry);
                }
            } catch (Exception e) {
                retry.setRetryCount(retry.getRetryCount() + 1);
                alarmRetryMapper.updateById(retry);
            }
        }
    }

    /**
     * 通用发送逻辑
     */
    private boolean doSendAlarm(String mgrId, String processName, String content, String alarmType) {
        log.info("【告警发送】管理节点：" + mgrId + "，进程：" + processName + "，告警类型：" + alarmType);
        OggAlarmLatestSend latestSend = latestSendMapper.selectByMgrAndProcess(mgrId, processName, alarmType);
        boolean needSend = true;
        if (latestSend != null) {
            long interval = (System.currentTimeMillis() - latestSend.getLastSendTime().getTime()) / 1000;
            needSend = interval >= alarmInterval;
            log.info("【告警发送】管理节点：" + mgrId + "，进程：" + processName + "，上次发送时间：" + latestSend.getLastSendTime() + "，间隔：" + interval + "秒，是否发送：" + needSend);
        }

        if (!needSend) {
           log.info("【限流忽略】管理节点：" + mgrId + "，进程：" + processName + "，未到告警间隔");
            return false;
        }
        // 2. 发送消息
        Map<String, Object> result = new HashMap<>();
        boolean sendSuccess;
        try {
            result = messageSender.sendMsg(content);
            sendSuccess = (boolean) result.get("sendSuccess");
        } catch (Exception e) {
            sendSuccess = false;
            log.error("【告警发送失败】管理节点：" + mgrId + "，进程：" + processName + "，发送内容：" + content, e);
        }

        // 3. 结果处理
        if (sendSuccess) {
            saveSendRecord(mgrId, processName, content, alarmType, (String) result.get("toUserNos"));
        } else {
            saveRetryRecord(mgrId, processName, content, alarmType, (String) result.get("toUserNos"));
        }
        return sendSuccess;
    }

    /**
     * 保存历史+最新发送记录
     */
    private void saveSendRecord(String mgrId, String processName, String content, String alarmType, String toUserNos) {
        Date now = new Date();

        // 1. 写入历史表
        OggAlarmSendHistory history = new OggAlarmSendHistory();
        history.setMgrId(mgrId);
        history.setProcessName(processName);
        history.setSendTime(now);
        history.setSendUsers(toUserNos);
        history.setAlarmContent(content);
        history.setAlarmType(alarmType);
        sendHistoryMapper.insert(history);

        // 2. 更新最新表
        OggAlarmLatestSend latestSend = latestSendMapper.selectByMgrAndProcess(mgrId, processName, alarmType);
        if (latestSend == null) {
            latestSend = new OggAlarmLatestSend();
            latestSend.setMgrId(mgrId);
            latestSend.setProcessName(processName);
            latestSend.setLastSendTime(now);
            latestSend.setAlarmType(alarmType);
            latestSendMapper.insert(latestSend);
        } else {
            latestSend.setLastSendTime(now);
            latestSendMapper.updateById(latestSend);
        }
    }

    /**
     * 保存待重试记录
     */
  private void saveRetryRecord(String mgrId, String processName, String content, String alarmType,String toUserNos) {
        OggAlarmRetry retry = new OggAlarmRetry();
        retry.setMgrId(mgrId);
        retry.setProcessName(processName);
        retry.setAlarmContent(content);
        retry.setAlarmType(alarmType);
        retry.setSendUsers(toUserNos);
        retry.setRetryCount(0);
        retry.setMaxRetry(maxRetry);
        retry.setCreateTime(new Date());
        alarmRetryMapper.insert(retry);
    }
}