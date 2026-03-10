package cc.ewell.oggstatusmonitor.exception;

import cc.ewell.oggstatusmonitor.common.result.ApiResponse;
import lombok.extern.slf4j.Slf4j;
import org.mybatis.spring.MyBatisSystemException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.sql.SQLException;

/**
 * 全局异常处理器
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * 主键/唯一约束冲突
     */
    @ExceptionHandler(DuplicateKeyException.class)
    public ApiResponse<Void> handleDuplicateKeyException(DuplicateKeyException e) {
        log.error("主键或唯一索引冲突: {}", e.getMessage());
        String message = parseDuplicateMessage(e.getMessage());
        return ApiResponse.error(message);
    }

    /**
     * MyBatis系统异常
     */
    @ExceptionHandler(MyBatisSystemException.class)
    public ApiResponse<Void> handleMyBatisException(MyBatisSystemException e) {
        Throwable cause = e.getCause();

        if (cause instanceof SQLException) {
            return handleSqlException((SQLException) cause);
        }

        log.error("MyBatis操作失败: {}", e.getMessage());
        return ApiResponse.error("数据库操作失败");
    }

    /**
     * SQL异常
     */
    @ExceptionHandler(SQLException.class)
    public ApiResponse<Void> handleSqlException(SQLException e) {
        int errorCode = e.getErrorCode();
        String message = e.getMessage();

        log.error("SQL异常 [{}]: {}", errorCode, message);

        // JDK 1.8 传统 switch 语句
        String userMessage;
        switch (errorCode) {
            case 1:
                userMessage = "数据已存在（主键或唯一约束冲突）";
                break;
            case 1400:
                userMessage = "必填字段不能为空";
                break;
            case 1401:
                userMessage = "输入值过大，超出字段长度限制";
                break;
            case 2291:
                userMessage = "关联数据不存在，请检查外键值";
                break;
            case 2292:
                userMessage = "数据已被引用，无法删除";
                break;
            case 12899:
                userMessage = "输入内容过长，超出最大长度限制";
                break;
            case 942:
                userMessage = "表或视图不存在";
                break;
            case 904:
                userMessage = "无效的列名";
                break;
            default:
                userMessage = "数据库操作失败，请联系管理员";
        }

        return ApiResponse.error(userMessage);
    }

    /**
     * 数据完整性违规
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ApiResponse<Void> handleDataIntegrityViolation(DataIntegrityViolationException e) {
        log.error("数据完整性违规: {}", e.getMessage());

        String message = e.getMessage();
        if (message != null && message.contains("ORA-01400")) {
            return ApiResponse.error("必填字段不能为空");
        }
        if (message != null && message.contains("ORA-02290")) {
            return ApiResponse.error("数据不符合约束条件");
        }

        return ApiResponse.error("数据格式错误");
    }

    /**
     * 业务异常
     */
    @ExceptionHandler(BusinessException.class)
    public ApiResponse<Void> handleBusinessException(BusinessException e) {
        log.warn("业务异常: {}", e.getMessage());
        return new ApiResponse<>(e.getCode(), e.getMessage(), null);
    }

    /**
     * 其他未知异常
     */
    @ExceptionHandler(Exception.class)
    public ApiResponse<Void> handleException(Exception e) {
        log.error("系统异常: {} ",e.getMessage());
        return ApiResponse.error("系统繁忙，请稍后重试{"+e.getMessage()+"}");
    }

    /**
     * 解析重复键冲突信息
     */
    private String parseDuplicateMessage(String message) {
        if (message == null) {
            return "数据已存在";
        }

        // MySQL: Duplicate entry 'xxx' for key 'uk_phone'
        if (message.contains("uk_")) {
            int start = message.indexOf("uk_");
            int end = message.indexOf("'", start);
            String field = end > 0 ? message.substring(start, end) : message.substring(start);

            // JDK 1.8 不能用 switch 表达式，用 if-else
            if ("uk_usercode".equals(field) || "PRIMARY".equals(field)) {
                return "用户编码已存在";
            } else if ("uk_phone".equals(field)) {
                return "手机号已被注册";
            } else if ("uk_email".equals(field)) {
                return "邮箱已被注册";
            } else {
                return "数据已存在(" + field + ")";
            }
        }

        // Oracle: ORA-00001
        if (message.contains("ORA-00001")) {
            if (message.contains("USERCODE") || message.contains("UK_USERCODE")) {
                return "用户编码已存在";
            } else if (message.contains("PHONE")) {
                return "手机号已被注册";
            } else if (message.contains("EMAIL")) {
                return "邮箱已被注册";
            } else {
                return "数据已存在";
            }
        }

        return "数据已存在";
    }
}
