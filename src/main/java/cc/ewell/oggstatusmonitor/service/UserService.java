package cc.ewell.oggstatusmonitor.service;

import cc.ewell.oggstatusmonitor.entity.User;

import java.util.List;

/**
 * 用户服务接口
 * <p>
 * 该接口定义了用户相关的服务方法，包括创建用户和获取启用用户列表等功能
 * </p>
 */
public interface UserService {
    /**
     * 创建用户
     * <p>
     * 创建新的用户记录
     * </p>
     * @param user 用户实体对象
     * @return User 创建成功的用户对象
     */
    User createUser(User user);
    
    /**
     * 获取所有启用的用户
     * <p>
     * 获取所有状态为启用的用户列表
     * </p>
     * @return List<User> 启用的用户列表
     */
    List<User> getAllEnableUsers();
    
    /**
     * 根据ID获取用户
     * <p>
     * 根据用户编码获取用户信息
     * </p>
     * @param id 用户编码
     * @return User 用户对象
     */
    User getById(String id);
    
    /**
     * 获取所有用户
     * <p>
     * 获取系统中所有用户的列表
     * </p>
     * @return List<User> 用户列表
     */
    List<User> list();
}
