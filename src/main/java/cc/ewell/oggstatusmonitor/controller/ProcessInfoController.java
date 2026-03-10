package cc.ewell.oggstatusmonitor.controller;

import cc.ewell.oggstatusmonitor.common.result.ApiResponse;
import cc.ewell.oggstatusmonitor.entity.ProcessInfo;
import cc.ewell.oggstatusmonitor.service.ProcessInfoService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 进程管理控制器
 * <p>
 * 该控制器处理OGG进程相关的HTTP请求，提供进程的初始化、更新等API
 * 所有API都以/api/process为前缀
 * </p>
 */
@Slf4j
@RestController
@RequestMapping("/api/process")
public class ProcessInfoController {
    @Autowired
    private ProcessInfoService processInfoService;
    
    /**
     * 获取所有进程列表
     * <p>
     * 获取系统中所有OGG进程的信息列表
     * </p>
     * @return ApiResponse<List<ProcessInfo>> 包含所有进程列表的API响应
     */
    @GetMapping
    public ApiResponse<List<ProcessInfo>> list() {
        try {
            List<ProcessInfo> processes = processInfoService.list();
            log.info("获取进程列表成功，数量: {}", processes.size());
            return ApiResponse.success(processes);
        } catch (Exception e) {
            log.error("获取进程列表失败: {}", e.getMessage(), e);
            return ApiResponse.error("获取进程列表失败: " + e.getMessage());
        }
    }
    
    /**
     * 初始化指定MGR的进程信息
     * <p>
     * 根据MGR ID初始化对应OGG实例的进程信息
     * </p>
     * @param mgrId MGR服务器ID
     * @return ApiResponse<List<ProcessInfo>> 包含进程信息列表的API响应
     */
    @PostMapping("/initByMgrId")
    public ApiResponse<List<ProcessInfo>> initProcessInfoByMgrId(String mgrId) {
        try {
            if (mgrId == null || mgrId.isEmpty()) {
                log.warn("MGR ID为空");
                return ApiResponse.error("MGR ID不能为空");
            }
            List<ProcessInfo> processes = processInfoService.initProcessInfoByMgrId(mgrId);
            log.info("初始化MGR进程信息成功，mgrId: {}, 进程数量: {}", mgrId, processes.size());
            return ApiResponse.success(processes);
        } catch (Exception e) {
            log.error("初始化MGR进程信息失败，mgrId: {}, 错误: {}", mgrId, e.getMessage(), e);
            return ApiResponse.error("初始化MGR进程信息失败: " + e.getMessage());
        }
    }
    
    /**
     * 初始化所有MGR的进程信息
     * <p>
     * 初始化所有OGG实例的进程信息，返回成功和失败的MGR列表
     * </p>
     * @return ApiResponse<Map<String, Object>> 包含初始化结果的API响应
     */
    @PostMapping("/initAll")
    public ApiResponse<Map<String, Object>> initAllProcessInfo() {
        try {
            Map<String, Object> result = processInfoService.initProcessAllInfo();
            log.info("初始化所有MGR进程信息成功");
            return ApiResponse.success(result);
        } catch (Exception e) {
            log.error("初始化所有进程信息失败: {}", e.getMessage(), e);
            return ApiResponse.error("初始化失败: " + e.getMessage());
        }
    }

    /**
     * 更新指定MGR的进程状态
     * <p>
     * 根据MGR ID更新对应OGG实例的进程状态
     * </p>
     * @param mgrId MGR服务器ID
     * @return ApiResponse<List<ProcessInfo>> 包含更新后进程信息列表的API响应
     */
    @PostMapping("/updateByMgrId")
    public ApiResponse< Map<String, Object>> updateByMgrId(String mgrId) {
        try {
            if (mgrId == null || mgrId.isEmpty()) {
                log.warn("MGR ID为空");
                return ApiResponse.error("MGR ID不能为空");
            }
            Map<String, Object> stringObjectMap = processInfoService.updateByMgrId(mgrId);
            log.info("更新MGR进程状态成功，mgrId: {}", mgrId);
            return ApiResponse.success(stringObjectMap);
        } catch (Exception e) {
            log.error("更新MGR进程状态失败，mgrId: {}, 错误: {}", mgrId, e.getMessage(), e);
            return ApiResponse.error("更新MGR进程状态失败: " + e.getMessage());
        }
    }


    /**
     * 更新所有MGR的进程状态
     * <p>
     * 更新所有OGG实例的进程状态
     * </p>
     * @return ApiResponse<Map<String, Object>> 包含更新结果和失败的MGR列表的API响应
     */
    @PostMapping("/updateAll")
    public ApiResponse< Map<String, Object>> updateAllProcessStatus() {
        Map<String, Object> stringObjectMap = processInfoService.updateAllProcessStatus();
        return ApiResponse.success(stringObjectMap);
    }
}
