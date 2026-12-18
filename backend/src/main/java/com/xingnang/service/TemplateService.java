package com.xingnang.service;

import com.xingnang.common.UserContext;
import com.xingnang.dto.SaveTemplateRequest;
import com.xingnang.dto.TemplateUpdateRequest;
import com.xingnang.entity.Template;
import com.xingnang.entity.TemplateItem;
import com.xingnang.entity.Trip;
import com.xingnang.entity.User;
import com.xingnang.exception.BizException;
import com.xingnang.mapper.TemplateItemMapper;
import com.xingnang.mapper.TemplateMapper;
import com.xingnang.mapper.TripItemMapper;
import com.xingnang.mapper.UserMapper;
import com.xingnang.util.WeightUtil;
import com.xingnang.vo.TemplateVO;
import com.xingnang.vo.TripItemVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class TemplateService {

    @Autowired
    private TemplateMapper templateMapper;

    @Autowired
    private TemplateItemMapper templateItemMapper;

    @Autowired
    private TripItemMapper tripItemMapper;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private TripGuard guard;

    public List<TemplateVO> list(Long userId, String keyword) {
        List<Template> templates = templateMapper.selectAccessible(userId, trimToNull(keyword));
        List<TemplateVO> result = new ArrayList<TemplateVO>();
        Map<Long, String> names = new HashMap<Long, String>();
        for (Template template : templates) {
            result.add(toVO(template, false, names));
        }
        return result;
    }

    public TemplateVO detail(Long id, Long userId) {
        Template template = templateMapper.findById(id);
        if (template == null) {
            throw new BizException(404, "模板不存在或已被删除");
        }
        checkVisible(template, userId);
        return toVO(template, true, new HashMap<Long, String>());
    }

    @Transactional
    public TemplateVO saveFromTrip(Long tripId, Long userId, SaveTemplateRequest request) {
        Trip trip = guard.requireTrip(tripId, userId);
        List<TripItemVO> items = tripItemMapper.selectVOByTrip(tripId, null, null, null, null);
        if (items.isEmpty()) {
            throw new BizException(400, "清单还是空的，先添加物品再保存为模板");
        }
        String name = request.getName().trim();
        if (name.length() > 40) {
            throw new BizException(400, "模板名称不能超过 40 个字");
        }
        Template sameName = templateMapper.findByUserAndName(userId, name);
        if (sameName != null) {
            throw new BizException(409, "你已有同名模板「" + name + "」，请换一个名称");
        }
        Template template = new Template();
        template.setUserId(userId);
        template.setName(name);
        template.setIsPublic(UserContext.isAdmin() && Boolean.TRUE.equals(request.getIsPublic()) ? 1 : 0);
        templateMapper.insert(template);
        for (TripItemVO item : items) {
            TemplateItem tplItem = new TemplateItem();
            tplItem.setTemplateId(template.getId());
            tplItem.setItemId(item.getItemId());
            tplItem.setName(item.getName());
            tplItem.setCategory(item.getCategory());
            tplItem.setQuantity(item.getQuantity());
            tplItem.setWeight(item.getWeight());
            templateItemMapper.insert(tplItem);
        }
        return toVO(templateMapper.findById(template.getId()), false, new HashMap<Long, String>());
    }

    @Transactional
    public TemplateVO update(Long id, TemplateUpdateRequest request) {
        Long userId = UserContext.userId();
        Template template = templateMapper.findById(id);
        if (template == null) {
            throw new BizException(404, "模板不存在或已被删除");
        }
        if (!template.getUserId().equals(userId) && !UserContext.isAdmin()) {
            throw new BizException(403, "只能修改自己创建的模板");
        }
        String name = request.getName().trim();
        Template sameName = templateMapper.findByUserAndName(template.getUserId(), name);
        if (sameName != null && !sameName.getId().equals(id)) {
            throw new BizException(409, "已有同名模板「" + name + "」，请换一个名称");
        }
        template.setName(name);
        if (UserContext.isAdmin() && request.getIsPublic() != null) {
            template.setIsPublic(request.getIsPublic() ? 1 : 0);
        }
        templateMapper.update(template);
        return toVO(templateMapper.findById(id), true, new HashMap<Long, String>());
    }

    @Transactional
    public void delete(Long id) {
        Long userId = UserContext.userId();
        Template template = templateMapper.findById(id);
        if (template == null) {
            throw new BizException(404, "模板不存在或已被删除");
        }
        if (!template.getUserId().equals(userId) && !UserContext.isAdmin()) {
            throw new BizException(403, "只能删除自己创建的模板");
        }
        templateItemMapper.deleteByTemplateId(id);
        templateMapper.deleteById(id);
    }

    private void checkVisible(Template template, Long userId) {
        if (!template.getUserId().equals(userId) && !Integer.valueOf(1).equals(template.getIsPublic())) {
            throw new BizException(403, "无权查看该模板");
        }
    }

    private TemplateVO toVO(Template template, boolean withItems, Map<Long, String> nameCache) {
        TemplateVO vo = new TemplateVO();
        Long userId = UserContext.userId();
        vo.setId(template.getId());
        vo.setUserId(template.getUserId());
        vo.setName(template.getName());
        vo.setIsPublic(Integer.valueOf(1).equals(template.getIsPublic()));
        vo.setCreatedAt(template.getCreatedAt());
        vo.setMine(template.getUserId().equals(userId));
        vo.setCanEdit(template.getUserId().equals(userId) || UserContext.isAdmin());
        String ownerName = nameCache.get(template.getUserId());
        if (ownerName == null) {
            User owner = userMapper.findById(template.getUserId());
            ownerName = owner == null ? "未知用户" : (owner.getRealName() == null || owner.getRealName().length() == 0
                    ? owner.getUsername() : owner.getRealName());
            nameCache.put(template.getUserId(), ownerName);
        }
        vo.setOwnerName(ownerName);

        List<TemplateItem> items = templateItemMapper.selectByTemplateId(template.getId());
        BigDecimal total = BigDecimal.ZERO;
        List<String> preview = new ArrayList<String>();
        List<TemplateVO.TemplateItemVO> itemVOs = new ArrayList<TemplateVO.TemplateItemVO>();
        for (TemplateItem item : items) {
            BigDecimal weight = WeightUtil.multiply(item.getWeight(), item.getQuantity());
            total = total.add(weight);
            if (preview.size() < 4) {
                preview.add(item.getName());
            }
            if (withItems) {
                TemplateVO.TemplateItemVO itemVO = new TemplateVO.TemplateItemVO();
                itemVO.setId(item.getId());
                itemVO.setItemId(item.getItemId());
                itemVO.setName(item.getName());
                itemVO.setCategory(item.getCategory());
                itemVO.setQuantity(item.getQuantity());
                itemVO.setWeight(item.getWeight());
                itemVOs.add(itemVO);
            }
        }
        vo.setItemCount(items.size());
        vo.setTotalWeight(total.setScale(2, RoundingMode.HALF_UP));
        vo.setPreviewNames(preview);
        vo.setItems(withItems ? itemVOs : null);
        return vo;
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() == 0 ? null : trimmed;
    }
}
