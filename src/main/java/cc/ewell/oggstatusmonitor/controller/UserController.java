package cc.ewell.oggstatusmonitor.controller;

import cc.ewell.oggstatusmonitor.common.result.ApiResponse;
import cc.ewell.oggstatusmonitor.entity.User;
import cc.ewell.oggstatusmonitor.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import javax.validation.Valid;

import java.util.List;

/**
 * 用户管理控制器
 * <p>
 * 该控制器处理用户相关的HTTP请求，提供用户的增删改查等API
 * 所有API都以/api/users为前缀
 * </p>
 */
@Slf4j
@RestController
@RequestMapping("/api/users")
public class UserController {
    /**
     * 用户服务，用于处理用户相关的业务逻辑
     */
    @Autowired
    private UserService userService;
    
    /**
     * 获取所有用户列表
     * <p>
     * 获取系统中所有用户的信息列表
     * </p>
     * @return ApiResponse<List<User>> 包含用户列表的API响应
     */
    @GetMapping
    public ApiResponse<List<User>> list() {
        try {
            List<User> users = userService.list();
            log.info("获取用户列表成功，数量: {}", users.size());
            return ApiResponse.success(users);
        } catch (Exception e) {
            log.error("获取用户列表失败: {}", e.getMessage(), e);
            return ApiResponse.error("获取用户列表失败: " + e.getMessage());
        }
    }

    /**
     * 根据ID获取用户信息
     * <p>
     * 根据用户编码获取用户的详细信息
     * </p>
     * @param id 用户编码
     * @return ApiResponse<User> 包含用户信息的API响应
     */
    @GetMapping("/{id}")
    public ApiResponse<User> get(@PathVariable String id) {
        try {
            User user = userService.getById(id);
            if (user == null) {
                log.warn("用户不存在，id: {}", id);
                return ApiResponse.error("用户不存在");
            }
            log.info("获取用户信息成功，id: {}", id);
            return ApiResponse.success(user);
        } catch (Exception e) {
            log.error("获取用户信息失败，id: {}, 错误: {}", id, e.getMessage(), e);
            return ApiResponse.error("获取用户信息失败: " + e.getMessage());
        }
    }

    /**
     * 创建新用户
     * <p>
     * 创建新的用户记录
     * </p>
     * @param user 用户实体，包含用户名、真实姓名、联系方式等信息
     * @return ApiResponse<User> 包含创建成功的用户信息的API响应
     */
    @PostMapping
    public ApiResponse<User> create(@Valid @RequestBody User user) {
        try {
            if (user == null) {
                log.warn("用户信息为空");
                return ApiResponse.error("用户信息不能为空");
            }
            User createdUser = userService.createUser(user);
            if (createdUser == null) {
                log.warn("创建用户失败");
                return ApiResponse.error("创建用户失败");
            }
            log.info("创建用户成功，id: {}", createdUser.getUsercode());
            return ApiResponse.success(createdUser);
        } catch (Exception e) {
            log.error("创建用户失败: {}", e.getMessage(), e);
            return ApiResponse.error("创建用户失败: " + e.getMessage());
        }
    }

}
