package cc.ewell.oggstatusmonitor.job;


import cc.ewell.oggstatusmonitor.service.OggAlarmService;
import cc.ewell.oggstatusmonitor.service.ProcessInfoService;
import cc.ewell.oggstatusmonitor.service.SmsUniversalService;
import lombok.RequiredArgsConstructor;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;


@Component
@RequiredArgsConstructor
public class OggMonitorJob {

    private final ProcessInfoService processInfoService;
    private final OggAlarmService alarmService;
    private final SmsUniversalService  smsUniversalService;


    @Scheduled(cron = "${ogg.monitor.cron}")
    public void monitorOggProcess() {
         processInfoService.updateAllProcessStatus();
    }
    @Scheduled(cron = "${ogg.alarm.retry.cron}")
    public void retryAlarm() {
        alarmService.retryAlarm();
    }
    @Scheduled(cron = "0 0 12 * * *")
    public void checkAlarmInterval() {
        smsUniversalService.sendMsg("【OGG监控提醒】OGG监控系统运行中，无异常信息。如有疑问，请联系管理员！");
    }
}