package com.xingnang.controller;

import com.xingnang.common.PageResult;
import com.xingnang.common.Result;
import com.xingnang.common.UserContext;
import com.xingnang.dto.ApplyOmissionRequest;
import com.xingnang.dto.OmissionCheckRequest;
import com.xingnang.dto.PreviewBatchRequest;
import com.xingnang.dto.SaveTemplateRequest;
import com.xingnang.dto.TripItemAddRequest;
import com.xingnang.dto.TripRequest;
import com.xingnang.service.OmissionService;
import com.xingnang.service.TemplateService;
import com.xingnang.service.TripItemService;
import com.xingnang.service.TripService;
import com.xingnang.vo.BatchResultVO;
import com.xingnang.vo.GeneratePreviewVO;
import com.xingnang.vo.OmissionApplyVO;
import com.xingnang.vo.ReviewVO;
import com.xingnang.vo.TemplateVO;
import com.xingnang.vo.TripCopyVO;
import com.xingnang.vo.TripItemVO;
import com.xingnang.vo.TripSummaryVO;
import com.xingnang.vo.TripVO;
import com.xingnang.vo.WeatherVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.List;

@RestController
@RequestMapping("/api/trips")
public class TripController {

    @Autowired
    private TripService tripService;

    @Autowired
    private TripItemService tripItemService;

    @Autowired
    private TemplateService templateService;

    @Autowired
    private OmissionService omissionService;

    @GetMapping
    public Result<PageResult<TripVO>> list(@RequestParam(required = false) String status,
                                           @RequestParam(required = false) String keyword,
                                           @RequestParam(defaultValue = "1") int page,
                                           @RequestParam(defaultValue = "6") int pageSize) {
        return Result.success(tripService.list(UserContext.userId(), status, keyword, page, pageSize));
    }

    @PostMapping
    public Result<TripVO> create(@Valid @RequestBody TripRequest request) {
        return Result.success(tripService.create(UserContext.userId(), request));
    }

    @GetMapping("/{id}")
    public Result<TripVO> detail(@PathVariable Long id) {
        return Result.success(tripService.get(id, UserContext.userId()));
    }

    @PutMapping("/{id}")
    public Result<TripVO> update(@PathVariable Long id, @Valid @RequestBody TripRequest request) {
        return Result.success(tripService.update(id, UserContext.userId(), request));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        tripService.delete(id, UserContext.userId());
        return Result.success();
    }

    @PostMapping("/{id}/copy")
    public Result<TripCopyVO> copy(@PathVariable Long id) {
        return Result.success(tripService.copy(id, UserContext.userId()));
    }

    @PostMapping("/{id}/generate-items")
    public Result<GeneratePreviewVO> generateItems(@PathVariable Long id) {
        return Result.success(tripService.generatePreview(id, UserContext.userId()));
    }

    @PostMapping("/{id}/items/batch")
    public Result<BatchResultVO> batchSave(@PathVariable Long id, @Valid @RequestBody PreviewBatchRequest request) {
        return Result.success(tripService.batchSave(id, UserContext.userId(), request));
    }

    @PostMapping("/{id}/items/apply-omissions")
    public Result<OmissionApplyVO> applyOmissions(@PathVariable Long id,
                                                  @RequestBody ApplyOmissionRequest request) {
        return Result.success(omissionService.apply(id, UserContext.userId(), request));
    }

    @PostMapping("/{id}/check-omissions")
    public Result<List<GeneratePreviewVO.RiskItemVO>> checkOmissions(@PathVariable Long id,
                                                                    @RequestBody(required = false) OmissionCheckRequest request) {
        return Result.success(omissionService.check(id, UserContext.userId(), request));
    }

    @GetMapping("/{id}/items")
    public Result<List<TripItemVO>> items(@PathVariable Long id,
                                          @RequestParam(required = false) String category,
                                          @RequestParam(required = false) Boolean packed,
                                          @RequestParam(required = false) Boolean essential,
                                          @RequestParam(required = false) String keyword) {
        return Result.success(tripItemService.list(id, UserContext.userId(), category, packed, essential, keyword));
    }

    @PostMapping("/{id}/items")
    public Result<TripItemVO> addItem(@PathVariable Long id, @Valid @RequestBody TripItemAddRequest request) {
        return Result.success(tripItemService.add(id, UserContext.userId(), request));
    }

    @GetMapping("/{id}/summary")
    public Result<TripSummaryVO> summary(@PathVariable Long id) {
        return Result.success(tripService.summary(id, UserContext.userId()));
    }

    @PostMapping("/{id}/apply-template/{templateId}")
    public Result<BatchResultVO> applyTemplate(@PathVariable Long id, @PathVariable Long templateId) {
        return Result.success(tripItemService.applyTemplate(id, UserContext.userId(), templateId));
    }

    @PostMapping("/{id}/save-template")
    public Result<TemplateVO> saveTemplate(@PathVariable Long id, @Valid @RequestBody SaveTemplateRequest request) {
        return Result.success(templateService.saveFromTrip(id, UserContext.userId(), request));
    }

    @GetMapping("/{id}/weather")
    public Result<WeatherVO> weather(@PathVariable Long id) {
        return Result.success(tripService.weather(id, UserContext.userId()));
    }

    @GetMapping("/{id}/review")
    public Result<ReviewVO> review(@PathVariable Long id) {
        return Result.success(tripService.review(id, UserContext.userId()));
    }
}
