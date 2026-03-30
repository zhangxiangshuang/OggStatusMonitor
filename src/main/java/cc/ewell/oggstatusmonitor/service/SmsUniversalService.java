package cc.ewell.oggstatusmonitor.service;

import cc.ewell.oggstatusmonitor.entity.SmsChannel;
import cc.ewell.oggstatusmonitor.entity.User;
import cc.ewell.oggstatusmonitor.mapper.SmsChannelMapper;
import cc.ewell.oggstatusmonitor.utils.ReflectFieldUtil;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.TypeReference;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 通用短信发送服务
 * 支持 GET/POST/FORM/JSON/XML 多种请求方式
 * 支持动态渠道配置、占位符替换
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SmsUniversalService {

    private final UserService userService;
    private final ReflectFieldUtil reflectFieldUtil;
    private final SmsChannelMapper smsChannelMapper;
    private final RestTemplate restTemplate;

    /**
     * 配置的用户字段（如 usercode）
     */
    @Value("${smsconfig.user-field}")
    private String configField;

    /**
     * 默认短信渠道编码
     */
    @Value("${smsconfig.channel-code}")
    private String channelCode;

    /**
     * 统一发送消息入口
     * @param content 消息内容
     * @return 发送结果
     */
    public Map<String, Object> sendMsg(String content) {
        Map<String, Object> result = new HashMap<>(4);
        try {
            // 获取所有启用用户
            List<User> userList = userService.getAllEnableUsers();
            if (userList == null || userList.isEmpty()) {
                log.warn("没有可用的接收用户");
                result.put("sendSuccess", false);
                result.put("msg", "无可用接收人");
                return result;
            }

            // 获取用户编号字段
            String userNos = reflectFieldUtil.getFieldValueAsString(userList, configField);
            Map<String, Object> params = new HashMap<>(2);
            params.put("toUserNos", userNos);
            params.put("content", content);

            // 发送
            boolean success = send(channelCode, params);
            result.put("sendSuccess", success);
            result.put("toUserNos", userNos);
            result.put("content", content);
            log.info("短信发送完成，结果：{}，接收人：{}", success, userNos);
        } catch (Exception e) {
            log.error("短信发送全局异常", e);
            result.put("sendSuccess", false);
            result.put("error", e.getMessage());
        }
        return result;
    }

    /**
     * 根据渠道发送消息
     * @param channelCode 渠道编码
     * @param params 动态参数
     * @return 是否发送成功
     */
    public boolean send(String channelCode, Map<String, Object> params) {
        // 查询有效渠道
        SmsChannel channel = smsChannelMapper.selectOne(new LambdaQueryWrapper<SmsChannel>()
                .eq(SmsChannel::getChannelCode, channelCode)
                .eq(SmsChannel::getStatus, 1));

        if (channel == null) {
            log.error("短信渠道不存在或已禁用：{}", channelCode);
            return false;
        }

        try {
            // 解析头部和请求参数
            Map<String, String> headerMap = JSON.parseObject(channel.getHeaderParams(), new TypeReference<Map<String, String>>() {});
            Map<String, Object> paramMap = JSON.parseObject(channel.getRequestParams(), new TypeReference<Map<String, Object>>() {});

            // 替换 ${key} 占位符
            String url = replacePlaceHolder(channel.getReqUrl(), params);
            replaceMapValue(paramMap, params);

            // 请求头
            HttpHeaders headers = new HttpHeaders();
            if (headerMap != null) {
                headerMap.forEach(headers::set);
            }

            // Content-Type
            String contentType = channel.getContentType().toLowerCase();
            setContentType(headers, contentType);

            // 请求体
            Object body = buildRequestBody(contentType, paramMap);
            HttpEntity<Object> requestEntity = new HttpEntity<>(body, headers);
            String resp = null;

            // 请求方式
            if (HttpMethod.GET.name().equalsIgnoreCase(channel.getReqMethod())) {
                resp = sendGet(url, headers, paramMap);
            } else {
                resp = sendPost(url, requestEntity);
            }

            log.info("短信发送完成 | 渠道：{} | 响应：{}", channelCode, resp);
            return isSuccess(resp, channel.getSuccessValue());

        } catch (Exception e) {
            log.error("短信发送异常 | 渠道：{}", channelCode, e);
            return false;
        }
    }

    /**
     * 发送GET请求
     */
    private String sendGet(String url, HttpHeaders headers, Map<String, Object> paramMap) {
        UriComponentsBuilder builder = UriComponentsBuilder.fromHttpUrl(url);
        paramMap.forEach((k, v) -> builder.queryParam(k, v));
        String getUrl = builder.toUriString();

        log.info("GET 请求：{}", getUrl);
        try {
            ResponseEntity<byte[]> response = restTemplate.exchange(getUrl, HttpMethod.GET, new HttpEntity<>(headers), byte[].class);
            return response.getBody() == null ? "" : new String(response.getBody(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            log.error("GET 请求失败", e);
            throw e;
        }
    }

    /**
     * 发送POST请求
     */
    private String sendPost(String url, HttpEntity<Object> requestEntity) {
        log.info("POST 请求：{}", url);
        try {
            ResponseEntity<byte[]> response = restTemplate.exchange(url, HttpMethod.POST, requestEntity, byte[].class);
            return response.getBody() == null ? "" : new String(response.getBody(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            log.error("POST 请求失败", e);
            throw e;
        }
    }

    /**
     * 设置请求类型
     */
    private void setContentType(HttpHeaders headers, String contentType) {
        switch (contentType) {
            case "json":
                headers.setContentType(MediaType.APPLICATION_JSON);
                break;
            case "xml":
                headers.setContentType(MediaType.TEXT_XML);
                break;
            default:
                headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        }
    }

    /**
     * 构建请求体
     */
    private Object buildRequestBody(String contentType, Map<String, Object> paramMap) throws Exception {
        if ("json".equals(contentType)) {
            return paramMap;
        }

        if ("xml".equals(contentType)) {
            StringBuilder xml = new StringBuilder();
            for (Map.Entry<String, Object> entry : paramMap.entrySet()) {
                xml.append("<").append(entry.getKey()).append(">");
                if (entry.getValue() instanceof Map) {
                    buildXmlNodes((Map<String, Object>) entry.getValue(), xml);
                }
                xml.append("</").append(entry.getKey()).append(">");
            }
            return xml.toString();
        }

        // form 表单
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        paramMap.forEach((k, v) -> form.add(k, String.valueOf(v)));
        return form;
    }

    /**
     * 递归构建XML节点
     */
    private void buildXmlNodes(Map<String, Object> map, StringBuilder xml) {
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            xml.append("<").append(entry.getKey()).append(">");
            if (entry.getValue() instanceof Map) {
                buildXmlNodes((Map<String, Object>) entry.getValue(), xml);
            } else {
                xml.append(entry.getValue() == null ? "" : entry.getValue());
            }
            xml.append("</").append(entry.getKey()).append(">");
        }
    }

    /**
     * 替换 ${key} 占位符
     */
    private String replacePlaceHolder(String str, Map<String, Object> params) {
        if (str == null || params == null) return str;
        String result = str;
        for (Map.Entry<String, Object> entry : params.entrySet()) {
            String key = "${" + entry.getKey() + "}";
            String value = entry.getValue() == null ? "" : String.valueOf(entry.getValue());
            result = result.replace(key, value);
        }
        return result;
    }

    /**
     * 递归替换Map中的占位符
     */
    private void replaceMapValue(Map<String, Object> map, Map<String, Object> params) {
        if (map == null || params == null) return;
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            if (entry.getValue() instanceof String) {
                map.put(entry.getKey(), replacePlaceHolder((String) entry.getValue(), params));
            } else if (entry.getValue() instanceof Map) {
                replaceMapValue((Map<String, Object>) entry.getValue(), params);
            }
        }
    }

    /**
     * 判断响应是否成功
     */
    private boolean isSuccess(String resp, String successValue) {
        return resp != null && successValue != null && resp.contains(successValue);
    }
}