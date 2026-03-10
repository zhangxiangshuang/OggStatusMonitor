package cc.ewell.oggstatusmonitor.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.util.Date;

/**
 * 进程最新发送表（用于限流判断）
 */
@Data
@TableName("OGG_ALARM_LATEST_SEND")
@KeySequence("SEQ_OGG_ALARM_LATEST_SEND")
public class OggAlarmLatestSend {
    @TableId(value = "ID", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("MGR_ID")
    private String mgrId;

    @TableField("PROCESS_NAME")
    private String processName;

    @TableField("LAST_SEND_TIME")
    private Date lastSendTime;
    @TableField("ALARM_TYPE")
    private String alarmType;
}