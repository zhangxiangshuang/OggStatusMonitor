package cc.ewell.oggstatusmonitor.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.apache.ibatis.type.JdbcType;
import javax.validation.constraints.Email;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

import java.util.Date;

/**
 * 用户实体类
 * <p>
 * 该类用于存储系统用户信息，对应数据库中的sys_user表
 * </p>
 */
@Data // 使用Lombok注解，自动生成getter、setter、toString等方法
@TableName("ogg_sys_user") // 指定映射的数据库表名
public class User {

    /**
     * 用户编码
     * 主键，唯一标识
     */
    @TableId("usercode")
    @NotBlank(message = "用户编码不能为空")
    @Size(max = 50, message = "用户编码长度不能超过50个字符")
    private String usercode;

    /**
     * 用户名
     * 系统登录账号，唯一标识
     */
    @TableField("username")
    @NotBlank(message = "用户名不能为空")
    @Size(max = 50, message = "用户名长度不能超过50个字符")
    private String username;

    /**
     * 密码
     * 使用BCrypt算法加密存储
     */
    @TableField("password")
    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 100, message = "密码长度必须在6-100个字符之间")
    private String password;

    /**
     * 手机号
     * 用户的联系电话
     */
    @TableField("phone")
    @Size(max = 20, message = "手机号长度不能超过20个字符")
    private String phone;

    /**
     * 邮箱
     * 用户的电子邮箱
     */
    @TableField("email")
    @Email(message = "邮箱格式不正确")
    @Size(max = 100, message = "邮箱长度不能超过100个字符")
    private String email;

    /**
     * 启用状态
     * true：启用，false：禁用
     */
    @TableField("enabled_flag")
    private Boolean enabledFlag;

    /**
     * 角色
     * 取值范围：
     * - ADMIN：管理员角色，拥有系统所有权限
     * - MONITOR：监控角色，只能查看服务器和监控数据
     */
    @TableField("role_type")
    @NotBlank(message = "角色类型不能为空")
    @Size(max = 20, message = "角色类型长度不能超过20个字符")
    private String roleType;

    /**
     * 创建时间
     * 数据插入时自动填充
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @TableField(value = "create_time", fill = FieldFill.INSERT, jdbcType = JdbcType.DATE) // 插入时自动填充
    private Date createTime;

    /**
     * 更新时间
     * 数据插入和更新时自动填充
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @TableField(value = "update_time", fill = FieldFill.INSERT_UPDATE, jdbcType = JdbcType.DATE) // 插入和更新时自动填充
    private Date updateTime;
}