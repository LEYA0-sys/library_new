package com.library.subscription.controller;

import com.library.subscription.common.R;
import com.library.subscription.entity.UserEvent;
import com.library.subscription.service.UserEventService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

/**
 * 事件埋点控制器
 */
@Api(tags = "事件埋点")
@RestController
@RequestMapping("/events")
public class EventController {

    @Autowired
    private UserEventService userEventService;

    @ApiOperation("保存用户行为事件")
    @PostMapping
    public R<Void> postEvent(@RequestBody UserEvent event) {
        try {
            userEventService.saveEvent(event);
            return R.success();
        } catch (Exception e) {
            e.printStackTrace();
            return R.error("保存事件失败: " + e.getMessage());
        }
    }
}
