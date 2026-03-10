package cc.ewell.oggstatusmonitor.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.util.Date;

/**
 * 告警待发送重试表（适配新表结构）
 */
@Data
@TableName("OGG_ALARM_RETRY")
@KeySequence(value ="SEQ_OGG_ALARM_RETRY")
public class OggAlarmRetry {

    @TableId(value = "ID", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("PROCESS_NAME")
    private String processName;

    @TableField("MGR_ID")
    private String mgrId;  // 新增：管理节点ID

    @TableField("ALARM_CONTENT")
    private String alarmContent;

    @TableField("RETRY_COUNT")
    private Integer retryCount;

    @TableField("MAX_RETRY")
    private Integer maxRetry;

    @TableField("CREATE_TIME")
    private Date createTime;

    @TableField("LAST_RETRY_TIME")
    private Date lastRetryTime;
    @TableField("ALARM_TYPE")
    private String alarmType;
    @TableField("SEND_USERS")
    private String sendUsers;
}