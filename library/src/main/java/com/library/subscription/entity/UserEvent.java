package com.library.subscription.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;

@Data
@TableName("user_event")
public class UserEvent implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId("id")
    private Long id;

    @TableField("user_id")
    private Long userId;

    @TableField("book_id")
    private Long bookId;

    @TableField("event_type")
    private String eventType;

    @TableField("event_value")
    private String eventValue;

    @TableField("duration_ms")
    private Integer durationMs;

    @TableField("created_at")
    private String createdAt;
}
