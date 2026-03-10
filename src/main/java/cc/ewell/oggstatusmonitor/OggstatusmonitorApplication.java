package cc.ewell.oggstatusmonitor;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.servlet.support.SpringBootServletInitializer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableCaching      // 保留缓存注解
@EnableAsync        // 保留异步注解
@EnableScheduling   // 保留定时任务注解
public class OggstatusmonitorApplication extends SpringBootServletInitializer {

    public static void main(String[] args) {
        // 保留main方法：Jar包运行时仍可使用，WAR包部署时该方法不会执行
        SpringApplication.run(OggstatusmonitorApplication.class, args);
    }

    /**
     * 重写configure方法：适配外部Tomcat启动Spring Boot应用
     * 外部Tomcat会通过这个方法加载Spring Boot上下文
     */
    @Override
    protected SpringApplicationBuilder configure(SpringApplicationBuilder application) {
        // 指定启动类的字节码文件，和main方法中的一致
        return application.sources(OggstatusmonitorApplication.class);
    }

}