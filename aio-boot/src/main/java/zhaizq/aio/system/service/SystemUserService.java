package zhaizq.aio.system.service;

import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import zhaizq.aio.system.mapper.SystemUserMapper;
import zhaizq.aio.system.mapper.entity.SystemUser;
import org.springframework.stereotype.Service;

@Service
public class SystemUserService extends ServiceImpl<SystemUserMapper, SystemUser> {
}
