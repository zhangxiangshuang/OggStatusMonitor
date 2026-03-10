package cc.ewell.oggstatusmonitor.service;

import cc.ewell.oggstatusmonitor.entity.MGRInfo;

import java.util.List;

public interface MGRInfoService {
    MGRInfo createMGRInfo(MGRInfo mgrInfo);
    MGRInfo getById(String id);
    List<MGRInfo> list();

    boolean updateById(MGRInfo mgrInfo);
}
