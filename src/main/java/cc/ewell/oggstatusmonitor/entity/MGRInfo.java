package cc.ewell.oggstatusmonitor.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.apache.ibatis.type.JdbcType;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;
import javax.validation.constraints.Min;
import javax.validation.constraints.Max;

import java.util.Date;

/**
 * OGG服务器实体类
 * <p>
 * 该类用于存储OGG（Oracle GoldenGate）服务器的配置信息，对应数据库中的mgr_info表
 * </p>
 */
@Data // 使用Lombok注解，自动生成getter、setter、toString等方法
@TableName("ogg_mgr_info") // 指定映射的数据库表名
public class MGRInfo {
    /**
     * 服务器ID
     * 主键，自增长
     */
    @TableId(type = IdType.ASSIGN_UUID) // 指定主键策略为自增长
    private String id;

    /**
     * 服务器名称
     * 用于标识和区分不同的OGG服务器
     */
    @TableField("name")
    @NotBlank(message = "服务器名称不能为空")
    @Size(max = 100, message = "服务器名称长度不能超过100个字符")
    private String name;

    /**
     * 服务器IP地址
     * OGG服务器的网络IP地址
     */
    @TableField("ip")
    @NotBlank(message = "服务器IP地址不能为空")
    @Size(max = 50, message = "服务器IP地址长度不能超过50个字符")
    private String ip;

    /**
     * 服务器端口
     * OGG服务器的监听端口
     */
    @TableField("port")
    @Min(value = 1, message = "服务器端口必须大于0")
    @Max(value = 65535, message = "服务器端口不能超过65535")
    private Integer port;

    /**
     * 启用状态
     * true：启用监控，false：禁用监控
     */
    @TableField("enabled_flag")
    private Boolean enabledFlag;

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
    /**
     * 初始化状态
     * true：已初始化，false：未初始化
     */
    @TableField("inited_flag")
    private Boolean initedFlag;
    /**
     * 运行状态
     *
     */
    @TableField("status")
    private String status;
}