package cc.ewell.oggstatusmonitor.controller;

import cc.ewell.oggstatusmonitor.common.result.ApiResponse;
import cc.ewell.oggstatusmonitor.entity.MGRInfo;
import cc.ewell.oggstatusmonitor.service.MGRInfoService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import javax.validation.Valid;

import java.util.List;

/**
 * MGR服务器管理控制器
 * <p>
 * 该控制器处理MGR服务器相关的HTTP请求，提供MGR服务器的增删改查等API
 * 所有API都以/api/mgr为前缀
 * </p>
 */
@Slf4j
@RestController
@RequestMapping("/api/mgr")
public class MGRInfoController {
    @Autowired
    private MGRInfoService mgrService;
    
    /**
     * 获取所有MGR服务器列表
     * <p>
     * 获取系统中所有MGR服务器的信息列表
     * </p>
     * @return ApiResponse<List<MGRInfo>> 包含MGR服务器列表的API响应
     */
    @GetMapping
    public ApiResponse<List<MGRInfo>> list() {
        try {
            List<MGRInfo> mgrInfos = mgrService.list();
            log.info("获取MGR服务器列表成功，数量: {}", mgrInfos.size());
            return ApiResponse.success(mgrInfos);
        } catch (Exception e) {
            log.error("获取MGR服务器列表失败: {}", e.getMessage(), e);
            return ApiResponse.error("获取MGR服务器列表失败: " + e.getMessage());
        }
    }

    /**
     * 根据ID获取MGR服务器信息
     * <p>
     * 根据MGR服务器ID获取详细信息
     * </p>
     * @param id MGR服务器ID
     * @return ApiResponse<MGRInfo> 包含MGR服务器信息的API响应
     */
    @GetMapping("/{id}")
    public ApiResponse<MGRInfo> get(@PathVariable String id) {
        try {
            MGRInfo mgrInfo = mgrService.getById(id);
            if (mgrInfo == null) {
                log.warn("MGR服务器不存在，id: {}", id);
                return ApiResponse.error("MGR服务器不存在");
            }
            log.info("获取MGR服务器信息成功，id: {}", id);
            return ApiResponse.success(mgrInfo);
        } catch (Exception e) {
            log.error("获取MGR服务器信息失败，id: {}, 错误: {}", id, e.getMessage(), e);
            return ApiResponse.error("获取MGR服务器信息失败: " + e.getMessage());
        }
    }

    /**
     * 创建新MGR服务器
     * <p>
     * 创建新的MGR服务器记录
     * </p>
     * @param mgrInfo MGR服务器实体，包含服务器名称、IP地址、端口等信息
     * @return ApiResponse<MGRInfo> 包含创建成功的MGR服务器信息的API响应
     */
    @PostMapping
    public ApiResponse<MGRInfo> create(@Valid @RequestBody MGRInfo mgrInfo) {
        try {
            if (mgrInfo == null) {
                log.warn("MGR服务器信息为空");
                return ApiResponse.error("MGR服务器信息不能为空");
            }
            MGRInfo createdMGRInfo = mgrService.createMGRInfo(mgrInfo);
            if (createdMGRInfo == null) {
                log.warn("创建MGR服务器失败");
                return ApiResponse.error("创建MGR服务器失败");
            }
            log.info("创建MGR服务器成功，id: {}", createdMGRInfo.getId());
            return ApiResponse.success(createdMGRInfo);
        } catch (Exception e) {
            log.error("创建MGR服务器失败: {}", e.getMessage(), e);
            return ApiResponse.error("创建MGR服务器失败: " + e.getMessage());
        }
    }

}
