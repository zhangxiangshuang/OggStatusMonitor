package cc.ewell.oggstatusmonitor.service.impl;

import cc.ewell.oggstatusmonitor.entity.User;
import cc.ewell.oggstatusmonitor.mapper.UserMapper;
import cc.ewell.oggstatusmonitor.service.UserService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;


@Service
public class UserServiceImpl extends ServiceImpl <UserMapper, User>implements UserService {


    /**
     * 创建用户
     * <p>
     * 创建新的用户记录，保存到数据库
     * </p>
     * @param user 用户实体对象
     * @return User 创建成功的用户对象，失败返回null
     */
    @Override
    public User createUser(User user) {
        if (this.save(user)) {
            return user;
        }
        return null;
    }
    
    /**
     * 获取所有启用的用户
     * <p>
     * 查询所有状态为启用的用户列表
     * </p>
     * @return List<User> 启用的用户列表
     */
    @Override
    public List<User> getAllEnableUsers() {
        LambdaQueryWrapper<User> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(User::getEnabledFlag, true);
        return this.list(queryWrapper);
    }
    
    /**
     * 根据ID获取用户
     * <p>
     * 根据用户编码获取用户信息
     * </p>
     * @param id 用户编码
     * @return User 用户对象
     */
    @Override
    public User getById(String id) {
        return super.getById(id);
    }
    
    /**
     * 获取所有用户
     * <p>
     * 获取系统中所有用户的列表
     * </p>
     * @return List<User> 用户列表
     */
    @Override
    public List<User> list() {
        return super.list();
    }

}
