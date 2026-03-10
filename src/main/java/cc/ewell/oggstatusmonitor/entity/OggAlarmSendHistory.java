package cc.ewell.oggstatusmonitor.entity;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.util.Date;

/**
 * 告警发送历史表（全量流水）
 */
@Data
@TableName("OGG_ALARM_SEND_HISTORY")
@KeySequence("SEQ_OGG_ALARM_SEND_HISTORY")
public class OggAlarmSendHistory {
    @TableId(value = "ID", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("MGR_ID")
    private String mgrId;

    @TableField("PROCESS_NAME")
    private String processName;

    @TableField("SEND_TIME")
    private Date sendTime;

    @TableField("SEND_USERS")
    private String sendUsers;

    @TableField("ALARM_CONTENT")
    private String alarmContent;

    @TableField("ALARM_TYPE")
    private String alarmType; // 异常/恢复
}