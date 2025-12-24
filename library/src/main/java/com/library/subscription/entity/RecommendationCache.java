package com.library.subscription.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;

@Data
@TableName("recommendation_cache")
public class RecommendationCache implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId
    @TableField("user_id")
    private Long userId;

    @TableField("context")
    private String context;

    @TableField("book_ids")
    private String bookIds; // comma separated book ids

    @TableField("updated_at")
    private String updatedAt;
}
