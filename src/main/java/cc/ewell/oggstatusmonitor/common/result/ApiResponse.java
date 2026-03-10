package cc.ewell.oggstatusmonitor.common.result;


import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * API响应封装类
 * <p>
 * 该类用于统一封装后端API的响应格式，包含状态码、响应消息和响应数据
 * 提供了静态的成功和错误响应方法，方便统一处理API返回结果
 * </p>
 * @param <T> 响应数据的泛型类型
 */
@Data // 使用Lombok注解，自动生成getter、setter、toString等方法
@NoArgsConstructor // 使用Lombok注解，自动生成无参构造方法
@AllArgsConstructor // 使用Lombok注解，自动生成全参构造方法
public class ApiResponse<T> {
    /**
     * 响应状态码
     * 200：成功，500：错误，其他：自定义状态码
     */
    private int code;

    /**
     * 响应消息
     * 描述响应的具体信息，如"success"、"操作成功"、"系统错误"等
     */
    private String message;

    /**
     * 响应数据
     * 泛型类型，根据不同API返回不同的数据结构
     */
    private T data;

    /**
     * 构建成功响应
     * @param data 响应数据
     * @param <T> 响应数据的泛型类型
     * @return 成功响应对象
     */
    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(200, "success", data);
    }

    /**
     * 构建错误响应
     * @param message 错误消息
     * @param <T> 响应数据的泛型类型
     * @return 错误响应对象
     */
    public static <T> ApiResponse<T> error(String message) {
        return new ApiResponse<>(500, message, null);
    }
}