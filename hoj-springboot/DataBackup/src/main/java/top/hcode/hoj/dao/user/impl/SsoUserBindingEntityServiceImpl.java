package top.hcode.hoj.dao.user.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;
import top.hcode.hoj.dao.user.SsoUserBindingEntityService;
import top.hcode.hoj.mapper.SsoUserBindingMapper;
import top.hcode.hoj.pojo.entity.user.SsoUserBinding;

/**
 * @Author: Himit_ZH
 * @Date: 2026/2/12
 * @Description: SSO绑定关系服务实现
 */
@Service
public class SsoUserBindingEntityServiceImpl extends ServiceImpl<SsoUserBindingMapper, SsoUserBinding>
        implements SsoUserBindingEntityService {
}
