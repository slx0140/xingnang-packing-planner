package com.xingnang.service;

import com.xingnang.common.LoginUser;
import com.xingnang.dto.LoginRequest;
import com.xingnang.entity.User;
import com.xingnang.exception.BizException;
import com.xingnang.mapper.UserMapper;
import com.xingnang.util.JwtUtil;
import com.xingnang.vo.LoginVO;
import com.xingnang.vo.UserVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtUtil jwtUtil;

    public LoginVO login(LoginRequest request) {
        String username = request.getUsername() == null ? "" : request.getUsername().trim();
        User user = userMapper.findByUsername(username);
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new BizException(401, "用户名或密码错误");
        }
        LoginUser loginUser = new LoginUser(user.getId(), user.getUsername(), user.getRealName(), user.getRole());
        LoginVO vo = new LoginVO();
        vo.setToken(jwtUtil.generate(loginUser));
        vo.setUser(toVO(user));
        return vo;
    }

    public UserVO currentUser(LoginUser loginUser) {
        User user = userMapper.findById(loginUser.getId());
        if (user == null) {
            throw new BizException(401, "账号不存在或已停用，请重新登录");
        }
        return toVO(user);
    }

    private UserVO toVO(User user) {
        UserVO vo = new UserVO();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setRealName(user.getRealName());
        vo.setRole(user.getRole());
        return vo;
    }
}
