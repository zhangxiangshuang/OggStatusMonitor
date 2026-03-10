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
import org.springframework.beans.factory.annotation.Autowired;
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

@Slf4j
@Service
@RequiredArgsConstructor
public class SmsUniversalService {
    @Autowired
    private UserService userService;
    @Autowired
    private ReflectFieldUtil reflectFieldUtil ;
    @Value("${smsconfig.user-field}")
    private String configField;
    @Value("${smsconfig.channel-code}")
    private String channelCode;
    private final RestTemplate restTemplate;

    private final SmsChannelMapper smsChannelMapper;


    public Map<String, Object> sendMsg(String conent){
        Map<String, Object> result = new HashMap<>();
        List<User> list = userService.getAllEnableUsers();
        String fieldValueAsString = reflectFieldUtil.getFieldValueAsString(list, configField);
        Map<String, Object> params = new HashMap<>();
        params.put("toUserNos", fieldValueAsString); // 接收人编号
        params.put("content", conent); // 消息内容
        boolean send = this.send(channelCode, params);
        result.put("sendSuccess", send);
        result.put("toUserNos", fieldValueAsString);
        return result;
    }


    public boolean send(String channelCode, Map<String, Object> params) {
        // 1.查询渠道
        SmsChannel channel = smsChannelMapper.selectOne(
                new LambdaQueryWrapper<SmsChannel>()
                        .eq(SmsChannel::getChannelCode, channelCode)
                        .eq(SmsChannel::getStatus, 1)
        );
        if (channel == null) {
            log.error("渠道不存在或已禁用：{}", channelCode);
            throw new RuntimeException("渠道不存在或已禁用");
        }

        try {
            // 2.解析头和参数
            Map<String, String> headerMap = JSON.parseObject(channel.getHeaderParams(),
                    new TypeReference<Map<String, String>>() {
                    });
            Map<String, Object> paramMap = JSON.parseObject(channel.getRequestParams(),
                    new TypeReference<Map<String, Object>>() {
                    });
            // 3.替换占位符 ${key}
            String url = replace(channel.getReqUrl(), params);
            replaceMapValue(paramMap, params);
            // 4.headers
            HttpHeaders headers = new HttpHeaders();
            if (headerMap != null) {
                headerMap.forEach(headers::set);
            }
            String contentType = channel.getContentType().toLowerCase();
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

            // 5.构建请求体
            Object body = buildBody(contentType, paramMap);
            HttpEntity<Object> requestEntity = new HttpEntity<>(body, headers);
            String method = channel.getReqMethod().toUpperCase();
            String resp;
            if ("GET".equals(method)) {
                UriComponentsBuilder builder = UriComponentsBuilder.fromHttpUrl(url);
                paramMap.forEach((k, v) -> builder.queryParam(k, v));
                String getUrl = builder.toUriString();
                log.info("GET请求URL: {}", getUrl);
                try {
                    ResponseEntity<byte[]> getResp = restTemplate.exchange(getUrl, HttpMethod.GET, new HttpEntity<>(headers), byte[].class);
                    byte[] getBody = getResp.getBody();
                    resp = getBody != null ? new String(getBody, StandardCharsets.UTF_8) : "";
                    log.info("GET响应状态码: {}", getResp.getStatusCode());
                    log.info("GET响应体: {}", resp);
                } catch (Exception e) {
                    log.error("GET请求失败: {}", e.getMessage(), e);
                    throw e;
                }
            } else {
                log.info("请求 URL: {}", url);
                log.info("请求参数: {}", paramMap);
                log.info("请求体: {}", body);
                ResponseEntity<byte[]> responseEntity = restTemplate.exchange(url, HttpMethod.POST, requestEntity, byte[].class);
                // 判空处理：避免 responseEntity.getBody() 为 null 时抛出异常
                byte[] responseBody = responseEntity.getBody();
                if (responseBody != null) {
                    resp = new String(responseBody, StandardCharsets.UTF_8);
                    log.info("原始响应体: {}", resp);
                } else {
                    log.warn("响应体为空，状态码: {}", responseEntity.getStatusCode());
                    resp = ""; // 设置默认值或根据业务逻辑处理
                }
                log.info("响应状态码: {}", responseEntity.getStatusCode());
                log.info("最终响应体: {}", resp);

                // resp = restTemplate.exchange(url, HttpMethod.POST, requestEntity, String.class).getBody();
            }
            log.info("发送短信渠道：{}，参数：{}，响应：{}", channelCode, paramMap, resp);
            // 6.判断成功
            return isSuccess(resp, channel.getSuccessValue());

        } catch (Exception e) {
            log.error("请求失败， 异常信息: {}", e.getMessage(), e);
            e.printStackTrace();
            return false;
        }
    }

    private Object buildBody(String contentType, Map<String, Object> paramMap) throws Exception {
        if ("json".equals(contentType)) {
            return paramMap;
        }


        if ("xml".equals(contentType)) {
            // 方案1：手动构建XML（推荐，无多余标签，可控性强）
            StringBuilder xmlBuilder = new StringBuilder();
            // 遍历Map（此时paramMap中应该只有一个核心节点，比如MtPacket）
            for (Map.Entry<String, Object> entry : paramMap.entrySet()) {
                String rootNode = entry.getKey(); // 比如 "MtPacket"
                Object rootValue = entry.getValue();
                // 生成根节点开始标签
                xmlBuilder.append("<").append(rootNode).append(">");
                // 递归生成子节点（rootValue应为嵌套Map）
                if (rootValue instanceof Map) {
                    buildXmlNodes((Map<String, Object>) rootValue, xmlBuilder);
                }
                // 生成根节点结束标签
                xmlBuilder.append("</").append(rootNode).append(">");
            }

            return xmlBuilder.toString();
        }

        // form
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        paramMap.forEach((k, v) -> form.add(k, String.valueOf(v)));
        return form;
    }
// 递归构建XML子节点的辅助方法
    private void buildXmlNodes(Map<String, Object> map, StringBuilder xmlBuilder) {
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            String nodeName = entry.getKey();
            Object nodeValue = entry.getValue();
            // 开始标签
            xmlBuilder.append("<").append(nodeName).append(">");
            // 处理值：如果是Map则递归，否则直接拼接值
            if (nodeValue instanceof Map) {
                buildXmlNodes((Map<String, Object>) nodeValue, xmlBuilder);
            } else {
                // 空值处理
                xmlBuilder.append(nodeValue == null ? "" : nodeValue);
            }
            // 结束标签
            xmlBuilder.append("</").append(nodeName).append(">");
        }
    }

    private String replace(String str, Map<String, Object> params) {
        if (str == null) return null;
        String result = str;
        for (Map.Entry<String, Object> e : params.entrySet()) {
            String placeholder = "${" + e.getKey() + "}";
            if (result.contains(placeholder)) {
                String value = e.getValue() == null ? "" : String.valueOf(e.getValue());
                result = result.replace(placeholder, value); // 非正则替换
            }
        }
        return result;
    }

    private void replaceMapValue(Map<String, Object> map, Map<String, Object> params) {
        for (Map.Entry<String, Object> e : map.entrySet()) {
            if (e.getValue() instanceof String) {
                map.put(e.getKey(), replace((String) e.getValue(), params));
            } else if (e.getValue() instanceof Map) {
                // 递归处理嵌套的 Map
                replaceMapValue((Map<String, Object>) e.getValue(), params);
            }
        }
    }


    private boolean isSuccess(String resp, String value) {
        if (resp == null || resp.isEmpty() || value == null) return false;
       // try {
         //   Map<String, Object> res = JSON.parseObject(resp);
         //   Object respValue = res.get(key);
      //      return respValue != null && value.equals(String.valueOf(respValue));
      //  } catch (Exception e) {
            // 非JSON响应，判断是否包含目标值
       //     return resp.contains(value);
      //  }
        return resp.contains(value);
    }
}