package cc.ewell.oggstatusmonitor.mapper;

import cc.ewell.oggstatusmonitor.entity.OggAlarmLatestSend;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
@Mapper
public interface OggAlarmLatestSendMapper  extends BaseMapper<OggAlarmLatestSend> {
    /**
     * 根据 MGR ID 和进程名查询最新发送记录
     * @param mgrId MGR 服务器 ID
     * @param processName 进程名称
     * @return 最新发送记录，不存在则返回 null
     */
    default OggAlarmLatestSend selectByMgrAndProcess(@Param("mgrId") String mgrId,
                                                     @Param("processName") String processName,
                                                     @Param("alarmType") String alarmType) {
        return this.selectOne(Wrappers.<OggAlarmLatestSend>lambdaQuery()
                .eq(OggAlarmLatestSend::getMgrId, mgrId)
                .eq(OggAlarmLatestSend::getProcessName, processName)
                .eq(OggAlarmLatestSend::getAlarmType, alarmType));
    }
}
