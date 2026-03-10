package cc.ewell.oggstatusmonitor.service.impl;

import cc.ewell.oggstatusmonitor.entity.MGRInfo;
import cc.ewell.oggstatusmonitor.mapper.MGRInfoMapper;
import cc.ewell.oggstatusmonitor.service.MGRInfoService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class MGRInfoServiceImpl extends ServiceImpl<MGRInfoMapper, MGRInfo> implements MGRInfoService {

    @Override
    public MGRInfo createMGRInfo(MGRInfo mgrInfo) {
        mgrInfo.setId( null);
        if (this.save(mgrInfo)) {
            return mgrInfo;
        }
        return null;
    }
    
    @Override
    public MGRInfo getById(String id) {
        return super.getById(id);
    }
    
    @Override
    public List<MGRInfo> list() {
        return super.list();
    }

    @Override
    public boolean updateById(MGRInfo mgrInfo) {
        return super.updateById(mgrInfo);
    }
}
