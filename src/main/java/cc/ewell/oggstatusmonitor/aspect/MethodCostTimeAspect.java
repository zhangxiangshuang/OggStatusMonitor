package cc.ewell.oggstatusmonitor.aspect;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;

/**
 * 方法耗时统计 AOP 切面
 * 统一统计 ProcessInfoService 中所有方法的执行耗时
 */
@Slf4j
@Aspect // 标记为切面类
@Component // 交给 Spring 管理
public class MethodCostTimeAspect {

    /**
     * 定义切点：匹配 ProcessInfoServiceImpl 中的所有公共方法
     * 可根据需要调整切点表达式，比如匹配整个 service 包下的所有方法
     */
    @Pointcut("execution(public * cc.ewell.oggstatusmonitor.service.impl.ProcessInfoServiceImpl.*(..))")
    public void methodCostTimePointcut() {}

    /**
     * 环绕通知：在方法执行前后统计耗时
     */
    @Around("methodCostTimePointcut()")
    public Object calculateCostTime(ProceedingJoinPoint joinPoint) throws Throwable {
        // 1. 获取方法信息
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        String methodName = method.getDeclaringClass().getName() + "." + method.getName();

        // 2. 记录开始时间
        long startTime = System.currentTimeMillis();

        Object result = null;
        try {
            // 3. 执行原方法
            result = joinPoint.proceed();
            return result;
        } catch (Throwable e) {
            // 方法执行异常时也记录耗时
            log.error("方法执行异常，方法名：{}", methodName, e);
            throw e;
        } finally {
            // 4. 计算耗时并打印日志
            long costTime = System.currentTimeMillis() - startTime;
            log.info("方法执行耗时统计 | 方法名：{} | 耗时：{} ms", methodName, costTime);

            // 可选：如果耗时超过阈值（比如500ms），打印警告日志
            if (costTime > 500) {
                log.warn("方法执行耗时过长 | 方法名：{} | 耗时：{} ms（阈值：500ms）", methodName, costTime);
            }
        }
    }
}