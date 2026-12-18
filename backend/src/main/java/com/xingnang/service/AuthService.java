package com.xingnang.service;

import com.xingnang.common.LoginUser;
import com.xingnang.dto.ChangePasswordRequest;
import com.xingnang.dto.LoginRequest;
import com.xingnang.dto.RegisterRequest;
import com.xingnang.dto.UpdateProfileRequest;
import com.xingnang.entity.User;
import com.xingnang.exception.BizException;
import com.xingnang.mapper.UserMapper;
import com.xingnang.util.JwtUtil;
import com.xingnang.vo.LoginVO;
import com.xingnang.vo.UserVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtUtil jwtUtil;

    /**
     * 注册：用户名唯一、密码 BCrypt 存储、默认 USER 角色；注册成功直接签发 JWT（自动登录）。
     */
    @Transactional
    public LoginVO register(RegisterRequest request) {
        String username = request.getUsername() == null ? "" : request.getUsername().trim();
        if (username.length() < 3 || username.length() > 20) {
            throw new BizException(400, "用户名需为 3-20 位");
        }
        String password = request.getPassword() == null ? "" : request.getPassword();
        if (password.length() < 6 || password.length() > 20) {
            throw new BizException(400, "密码长度需为 6-20 位");
        }
        if (request.getConfirmPassword() == null || !password.equals(request.getConfirmPassword())) {
            throw new BizException(400, "两次输入的密码不一致");
        }
        if (userMapper.findByUsername(username) != null) {
            throw new BizException(409, "用户名已存在");
        }
        User user = new User();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setRealName(trimToEmpty(request.getRealName()));
        user.setEmail(trimToEmpty(request.getEmail()));
        user.setPhone(trimToEmpty(request.getPhone()));
        user.setRole("USER");
        try {
            userMapper.insert(user);
        } catch (DuplicateKeyException e) {
            // 并发注册同名时由唯一索引 uk_user_username 兜底
            throw new BizException(409, "用户名已存在");
        }
        return buildLoginVO(userMapper.findById(user.getId()));
    }

    public LoginVO login(LoginRequest request) {
        String username = request.getUsername() == null ? "" : request.getUsername().trim();
        User user = userMapper.findByUsername(username);
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new BizException(401, "用户名或密码错误");
        }
        return buildLoginVO(user);
    }

    public UserVO currentUser(LoginUser loginUser) {
        return toVO(requireUser(loginUser.getId()));
    }

    /** 个人中心：仅按 JWT 中的 userId 更新自己的姓名、邮箱、手机号 */
    @Transactional
    public UserVO updateProfile(Long userId, UpdateProfileRequest request) {
        User user = requireUser(userId);
        user.setRealName(trimToEmpty(request.getRealName()));
        user.setEmail(trimToEmpty(request.getEmail()));
        user.setPhone(trimToEmpty(request.getPhone()));
        userMapper.updateProfile(user);
        return toVO(userMapper.findById(userId));
    }

    /** 修改密码：校验原密码，新密码重新 BCrypt 加密 */
    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        User user = requireUser(userId);
        if (!passwordEncoder.matches(request.getOldPassword(), user.getPasswordHash())) {
            throw new BizException(400, "原密码不正确");
        }
        if (request.getNewPassword().equals(request.getOldPassword())) {
            throw new BizException(400, "新密码不能与原密码相同");
        }
        if (request.getConfirmPassword() != null && !request.getConfirmPassword().equals(request.getNewPassword())) {
            throw new BizException(400, "两次输入的新密码不一致");
        }
        userMapper.updatePassword(userId, passwordEncoder.encode(request.getNewPassword()));
    }

    private User requireUser(Long userId) {
        User user = userId == null ? null : userMapper.findById(userId);
        if (user == null) {
            throw new BizException(401, "账号不存在或已停用，请重新登录");
        }
        return user;
    }

    private LoginVO buildLoginVO(User user) {
        LoginUser loginUser = new LoginUser(user.getId(), user.getUsername(), user.getRealName(), user.getRole());
        LoginVO vo = new LoginVO();
        vo.setToken(jwtUtil.generate(loginUser));
        vo.setUser(toVO(user));
        return vo;
    }

    private UserVO toVO(User user) {
        UserVO vo = new UserVO();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setRealName(user.getRealName() == null ? "" : user.getRealName());
        vo.setEmail(user.getEmail() == null ? "" : user.getEmail());
        vo.setPhone(user.getPhone() == null ? "" : user.getPhone());
        vo.setRole(user.getRole());
        vo.setCreatedAt(user.getCreatedAt());
        return vo;
    }

    private String trimToEmpty(String value) {
        return value == null ? "" : value.trim();
    }
}
