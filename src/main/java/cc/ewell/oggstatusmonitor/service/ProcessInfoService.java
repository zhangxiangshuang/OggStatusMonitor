package cc.ewell.oggstatusmonitor.service;

import cc.ewell.oggstatusmonitor.entity.ProcessInfo;

import java.util.List;
import java.util.Map;

/**
 * OGG进程服务接口
 * <p>
 * 该接口定义了OGG进程相关的服务方法，包括初始化、更新和获取进程信息等功能
 * </p>
 */
public interface ProcessInfoService  {
    /**
     * 初始化指定MGR的进程信息
     * <p>
     * 根据MGR ID获取并初始化对应OGG实例的进程信息
     * </p>
     * @param mgrId MGR服务器ID
     * @return List<ProcessInfo> 进程信息列表
     */
    List<ProcessInfo> initProcessInfoByMgrId(String mgrId);
    
    /**
     * 初始化所有MGR的进程信息
     * <p>
     * 获取并初始化所有OGG实例的进程信息
     * </p>
     * @return Map<String, Object> 包含所有进程信息的映射
     */
    Map<String, Object> initProcessAllInfo();
    
    /**
     * 更新指定MGR的进程状态
     * <p>
     * 根据MGR ID更新对应OGG实例的进程状态
     * </p>
     * @param mgrId MGR服务器ID
     * @return List<ProcessInfo> 更新后的进程信息列表
     */
    Map<String, Object> updateByMgrId(String mgrId);
    
    /**
     * 更新所有进程状态
     * <p>
     * 更新所有OGG实例的进程状态
     * </p>
     */
    Map<String, Object>  updateAllProcessStatus();
    
    /**
     * 获取进程参数信息
     * <p>
     * 根据进程ID获取进程的详细参数信息
     * </p>
     * @param processId 进程ID
     */
    void getProcessParamInfo(String processId);
    
    /**
     * 获取所有进程列表
     * <p>
     * 获取系统中所有OGG进程的信息列表
     * </p>
     * @return List<ProcessInfo> 进程信息列表
     */
    List<ProcessInfo> list();
}
