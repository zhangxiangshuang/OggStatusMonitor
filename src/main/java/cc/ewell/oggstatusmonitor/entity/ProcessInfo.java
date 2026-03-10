package cc.ewell.oggstatusmonitor.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.apache.ibatis.type.JdbcType;

import java.util.Date;

/**
 * OGG进程信息实体类
 * <p>
 * 该类用于存储OGG（Oracle GoldenGate）进程的状态信息，对应数据库中的process_info表
 * </p>
 */
@TableName("ogg_process_info")
@Data
public class ProcessInfo {
    /**
     * 进程ID
     * 主键，唯一标识
     */
    @TableId(type = IdType.ASSIGN_UUID) // 指定主键策略
    private  String id;
    
    /**
     * 关联的MGR服务器ID
     * 外键，关联mgr_info表的id字段
     */
    @TableField("mgr_id")
    private String mgrId;
    
    /**
     * 进程类型
     * 如EXTRACT、REPLICAT、MANAGER等
     */
    @TableField("process_type")
    private String processType;
    
    /**
     * 进程名称
     * 进程的唯一名称
     */
    @TableField("process_name")
    private String processName;
    
    /**
     * 进程状态
     * 如RUNNING、STOPPED、ABENDED等
     */
    @TableField("process_status")
    private String processStatus;
    
    /**
     * 启用状态
     * true：启用监控，false：禁用监控
     */
    @TableField("enabled_flag")
    private boolean enabledFlag;
    
    /**
     * 进程参数信息
     * 存储进程的配置参数
     */
    @TableField(value = "param_info", updateStrategy = FieldStrategy.NOT_NULL)
    private String paramInfo;
    
    /**
     * 包含的表
     * 存储进程处理的表名列表
     */
    @TableField(value = "inclued_tables", updateStrategy = FieldStrategy.NOT_NULL)
    private String incluedTables;

    /**
     * 创建时间
     * 数据插入时自动填充
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @TableField(value = "create_time", fill = FieldFill.INSERT,jdbcType = JdbcType.DATE) // 插入时自动填充
    private Date createTime;
    /**
     * 更新时间
     * 数据插入和更新时自动填充
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @TableField(value = "update_time", fill = FieldFill.INSERT_UPDATE,jdbcType = JdbcType.DATE) // 插入和更新时自动填充
    private Date updateTime;

}
