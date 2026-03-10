package cc.ewell.oggstatusmonitor.utils;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

@Component
public class ConfigCopyToBinUtil {

    /**
     * resources下的源配置文件（根据你的实际路径修改，比如config/connection.properties）
     */
    private static final String SOURCE_CONFIG = "connection.properties";
    /**
     * 目标路径：bin/config/connection.properties
     */
    private static final String TARGET_DIR = "config"; // bin下的子目录
    private static final String TARGET_FILE_NAME = "connection.properties";

    @PostConstruct
    public void copyConfigToBin() {
        // 1. 获取Tomcat/bin目录（核心：user.dir指向Tomcat的bin目录）
        String tomcatBinPath = System.getProperty("user.dir");
        // 2. 构建目标目录：bin/config
        File targetConfigDir = new File(tomcatBinPath, TARGET_DIR);
        // 3. 构建最终目标文件：bin/config/connection.properties
        File targetFile = new File(targetConfigDir, TARGET_FILE_NAME);

        try (InputStream inputStream = getClass().getClassLoader().getResourceAsStream(SOURCE_CONFIG)) {
            // 校验源文件是否存在
            if (inputStream == null) {
                System.err.println("❌ 源配置文件不存在：resources/" + SOURCE_CONFIG);
                return;
            }

            // 自动创建config目录（如果不存在）
            if (!targetConfigDir.exists()) {
                boolean mkdirSuccess = targetConfigDir.mkdirs();
                if (mkdirSuccess) {
                    System.out.println("✅ 已创建目录：" + targetConfigDir.getAbsolutePath());
                } else {
                    System.err.println("❌ 创建目录失败：" + targetConfigDir.getAbsolutePath());
                    return;
                }
            }

            // 拷贝文件到目标路径
            if (!targetFile.exists()) {
                Files.copy(inputStream, targetFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
                System.out.println("✅ 配置文件已拷贝到：" + targetFile.getAbsolutePath());
            } else {
                System.out.println("ℹ️ 配置文件已存在：" + targetFile.getAbsolutePath() + "，无需拷贝");
            }

        } catch (IOException e) {
            System.err.println("❌ 拷贝配置文件失败：" + e.getMessage());
            e.printStackTrace();
        }
    }
}