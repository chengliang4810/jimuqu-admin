package com.jimuqu.common.satoken.config;

import cn.dev33.satoken.exception.SaJsonConvertException;
import cn.dev33.satoken.json.SaJsonTemplateForSnack4;
import cn.dev33.satoken.session.SaSession;
import com.jimuqu.common.core.domain.dto.PostDTO;
import com.jimuqu.common.core.domain.dto.RoleDTO;
import com.jimuqu.common.core.domain.model.LoginUser;
import com.jimuqu.common.core.domain.model.PasswordLoginBody;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** 验证登录会话所需类型被精确允许，其他业务类型仍被默认拒绝。 */
class SaTokenJsonTypeCompatibilityTest {

    /** 用户及嵌套角色、岗位数据应能通过真实会话 JSON 往返转换。 */
    @Test
    void allowsTheExistingLoginSessionModel() {
        RoleDTO role = new RoleDTO();
        role.setRoleId(7L);
        PostDTO post = new PostDTO();
        post.setPostId(8L);
        LoginUser user = new LoginUser();
        user.setUserId(42L);
        user.setRoles(List.of(role));
        user.setPosts(List.of(post));
        SaSession session = new SaSession("compatibility-session");
        session.set("loginUser", user);
        SaJsonTemplateForSnack4 json = new SaJsonTemplateForSnack4();

        SaSession restored = json.jsonToObject(json.objectToJson(session), SaSession.class);
        LoginUser restoredUser = assertInstanceOf(LoginUser.class, restored.get("loginUser"));
        assertEquals(42L, restoredUser.getUserId());
        assertEquals(7L, restoredUser.getRoles().getFirst().getRoleId());
        assertEquals(8L, restoredUser.getPosts().getFirst().getPostId());
    }

    /** 未列入会话白名单的登录请求模型不得作为多态对象读取。 */
    @Test
    void rejectsUnregisteredApplicationTypes() {
        SaSession session = new SaSession("untrusted-session");
        session.set("untrusted", new PasswordLoginBody());
        SaJsonTemplateForSnack4 json = new SaJsonTemplateForSnack4();
        String value = json.objectToJson(session);
        assertThrows(SaJsonConvertException.class, () -> json.jsonToObject(value, SaSession.class));
    }
}
