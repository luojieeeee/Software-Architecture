package com.jianai.app.auth.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.jianai.app.auth.dto.UserAccountResponse;
import com.jianai.app.infrastructure.persistence.*;
import com.jianai.common.exception.*;
import com.jianai.common.security.CurrentUserHolder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class UserAccountApplicationService {
    private final SysUserMapper users;

    @Transactional(readOnly=true)
    public List<UserAccountResponse> list() {
        return users.selectList(new LambdaQueryWrapper<SysUserPO>()
                .select(SysUserPO::getId, SysUserPO::getUsername, SysUserPO::getNickname, SysUserPO::getStatus, SysUserPO::getStoreId)
                .orderByDesc(SysUserPO::getId)).stream()
                .map(u -> new UserAccountResponse(u.getId(),u.getUsername(),u.getNickname(),u.getStatus(),u.getStoreId())).toList();
    }

    @Transactional
    public void changeStatus(Long id, int status) {
        if (status != 0 && status != 1) throw new BizException(ErrorCode.BAD_REQUEST, "请选择正常或禁用");
        if (Objects.equals(CurrentUserHolder.getOrAnonymous().userId(), id)) throw new BizException(ErrorCode.CONFLICT, "请使用另一管理员账号修改当前账号状态");
        SysUserPO user = users.selectById(id);
        if (user == null) throw new BizException(ErrorCode.NOT_FOUND, "账号不存在");
        if (Objects.equals(user.getStatus(), status)) return;
        users.update(null, new LambdaUpdateWrapper<SysUserPO>().eq(SysUserPO::getId,id)
                .set(SysUserPO::getStatus,status).setSql("version = version + 1"));
    }
}
