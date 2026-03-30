package cc.ewell.oggstatusmonitor;

import cc.ewell.oggstatusmonitor.core.OGGConnectionManager;
import cc.ewell.oggstatusmonitor.core.OGGProcessMonitor;
import cc.ewell.oggstatusmonitor.entity.MGRInfo;
import cc.ewell.oggstatusmonitor.entity.ProcessInfo;
import cc.ewell.oggstatusmonitor.entity.User;
import cc.ewell.oggstatusmonitor.service.OggAlarmService;
import cc.ewell.oggstatusmonitor.service.SmsUniversalService;
import cc.ewell.oggstatusmonitor.service.UserService;
import cc.ewell.oggstatusmonitor.service.impl.ProcessInfoServiceImpl;
import cc.ewell.oggstatusmonitor.service.impl.UserServiceImpl;
import cc.ewell.oggstatusmonitor.utils.ReflectFieldUtil;
import com.goldengate.gdsc.server.net.ggsci.ConnectException;
import com.goldengate.gdsc.server.net.ggsci.Connection;
import com.goldengate.gdsc.server.net.ggsci.Response;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@SpringBootTest
class OggstatusmonitorApplicationTests {
    @Autowired
    private OggAlarmService alarmService;

    @Autowired
    private SmsUniversalService smsUniversalService;

    @Test
    void testSendAlarm() {
        String mgrId = "MGR_ID";
        String processName = "processName";
        String content = "ogg监控消息发送测试";
        //alarmService.sendAbnormalAlarm(mgrId, processName, content);
        //alarmService.sendRecoverAlarm(mgrId, processName, content);
    }


    @Test
    void testSendSms() {
        String content = "ogg监控消息发送测试";
        Map<String, Object> params = new HashMap<>();
        //params.put("toUserNos", "GCS1001");
        params.put("toUserNos", "17854113773");
        params.put("content", content);
        //boolean send = smsUniversalService.send("jyfy_xxpt_form", params);
        boolean send = smsUniversalService.send("jyfy_sms_xml", params);
        System.out.println(send);
    }
}
