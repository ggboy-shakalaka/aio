package zhaizq.aio.blog.service;

import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import zhaizq.aio.blog.mapper.BlogHistoryMapper;
import zhaizq.aio.blog.mapper.BlogInfoMapper;
import zhaizq.aio.blog.mapper.entity.BlogInfo;
import zhaizq.aio.common.BusinessException;
import zhaizq.aio.system.mapper.entity.SystemUser;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;

@Service
public class BlogService extends ServiceImpl<BlogInfoMapper, BlogInfo> {
    @Autowired
    private BlogHistoryMapper blogHistoryMapper;

    public void checkLevel(int id, SystemUser user) {
        BlogInfo blog = this.getById(id);
        if (blog.getLevel() > user.getLevel()) throw new BusinessException("level is to high");
    }

    @Transactional(rollbackFor = Exception.class)
    public void save(BlogInfo blog, Integer operator) {
        blog.setDel(false);
        blog.setUpdateUid(operator);
        blog.setUpdateTime(new Date());

        if (blog.getId() == null) {
            blog.setOrder(Integer.MAX_VALUE);
            blog.setCreateTime(blog.getUpdateTime());
            baseMapper.insert(blog);
        } else {
            blog.setCreateTime(null);
            baseMapper.updateById(blog);
        }

        blogHistoryMapper.save(blog);
    }
}
