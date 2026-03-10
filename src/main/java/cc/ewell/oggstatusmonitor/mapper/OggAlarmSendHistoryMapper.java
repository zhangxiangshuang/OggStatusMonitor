package cc.ewell.oggstatusmonitor.mapper;

import cc.ewell.oggstatusmonitor.entity.OggAlarmSendHistory;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 告警发送历史表Mapper
 */@Mapper
public interface OggAlarmSendHistoryMapper extends BaseMapper<OggAlarmSendHistory> {
}