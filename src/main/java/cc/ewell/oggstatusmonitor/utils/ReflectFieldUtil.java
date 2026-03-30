package cc.ewell.oggstatusmonitor.utils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
@Slf4j
@Component
public class ReflectFieldUtil {

    /**
     * 从单个对象获取字段值
     */
    public Object getFieldValue(Object entity, String fieldName) {
        if (entity == null || fieldName == null || fieldName.isEmpty()) {
            return null;
        }
        try {
            Field field = entity.getClass().getDeclaredField(fieldName);
            field.setAccessible(true);
            return field.get(entity);
        } catch (Exception e) {
            log.error("获取字段值异常,请检查字段是否配置正确，异常信息：{}", e.getMessage());
            return null;
        }
    }

    /**
     * 【你现在要的】
     * 从 List 集合中，批量获取 配置的字段名 的值
     * 返回：该字段所有值的集合
     */
    public List<Object> getFieldValueList(List<?> entityList, String fieldName) {
        List<Object> resultList = new ArrayList<>();
        if (entityList == null || entityList.isEmpty()) {
            return resultList;
        }
        for (Object entity : entityList) {
            Object value = getFieldValue(entity, fieldName);
            resultList.add(value);
        }
        return resultList;
    }


    /**
     * 从 List 集合中，批量获取配置的字段名的值，并用逗号拼接成字符串
     * @param entityList 实体列表
     * @param fieldName 字段名
     * @return 用逗号隔开的字段值字符串，如果列表为空则返回空字符串
     */
    public String getFieldValueAsString(List<?> entityList, String fieldName) {
        List<Object> fieldValueList = getFieldValueList(entityList, fieldName);
        if (fieldValueList.isEmpty()) {
            return "";
        }
        return String.join(",", fieldValueList.stream()
                .map(v -> v != null ? v.toString() : "")
                .toArray(String[]::new));
    }
    /**
     * 给单个对象设置值
     */
    public void setFieldValue(Object entity, String fieldName, Object value) {
        try {
            Field field = entity.getClass().getDeclaredField(fieldName);
            field.setAccessible(true);
            field.set(entity, value);
        } catch (Exception e) {
            log.error("设置字段值异常,请检查字段是否配置正确，异常信息：{}", e.getMessage());
            throw new RuntimeException(e);
        }
    }
}