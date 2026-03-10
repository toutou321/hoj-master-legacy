package top.hcode.hoj.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.springframework.stereotype.Repository;
import top.hcode.hoj.pojo.entity.user.SsoUserBinding;

/**
 * @Author: Himit_ZH
 * @Date: 2026/2/12
 * @Description: SSO绑定关系Mapper
 */
@Mapper
@Repository
public interface SsoUserBindingMapper extends BaseMapper<SsoUserBinding> {
}
