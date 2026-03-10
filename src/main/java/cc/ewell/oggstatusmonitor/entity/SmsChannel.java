package cc.ewell.oggstatusmonitor.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 短信通道实体类
 * <p>
 * 该类用于存储短信发送通道的配置信息，对应数据库中的sms_channel表
 * </p>
 */
@Data
@TableName("ogg_sms_channel")
public class SmsChannel {
    /**
     * 通道ID
     * 主键，自增长
     */
    @TableId(type = IdType.AUTO)
    private Long id;
    
    /**
     * 通道编码
     * 短信通道的唯一标识
     */
    @TableField("channel_code")
    private String channelCode;
    
    /**
     * 请求URL
     * 短信发送API的URL地址
     */
    @TableField("req_url")
    private String reqUrl;
    
    /**
     * 请求方法
     * HTTP请求方法，如POST、GET等
     */
    @TableField("req_method")
    private String reqMethod;
    
    /**
     * 内容类型
     * HTTP请求的Content-Type，如application/json
     */
    @TableField("content_type")
    private String contentType;
    
    /**
     * 头部参数
     * HTTP请求的头部参数，JSON格式
     */
    @TableField("header_params")
    private String headerParams;
    
    /**
     * 请求参数
     * 短信发送的请求参数模板，JSON格式
     */
    @TableField("request_params")
    private String requestParams;
    
    /**
     * 成功值
     * 短信发送成功的返回标识
     */
    @TableField("success_value")
    private String successValue;
    
    /**
     * 状态
     * 通道状态：1-启用，0-禁用
     */
    @TableField("status")
    private Integer status;

}
