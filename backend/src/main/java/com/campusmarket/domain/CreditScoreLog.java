package com.campusmarket.domain;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("credit_score_logs")
public class CreditScoreLog {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private Integer delta;
    private Integer scoreBefore;
    private Integer scoreAfter;
    private CreditReason reason;
    private String referenceType;
    private Long referenceId;
    private String idempotencyKey;
    private String note;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Integer getDelta() { return delta; }
    public void setDelta(Integer delta) { this.delta = delta; }
    public Integer getScoreBefore() { return scoreBefore; }
    public void setScoreBefore(Integer scoreBefore) { this.scoreBefore = scoreBefore; }
    public Integer getScoreAfter() { return scoreAfter; }
    public void setScoreAfter(Integer scoreAfter) { this.scoreAfter = scoreAfter; }
    public CreditReason getReason() { return reason; }
    public void setReason(CreditReason reason) { this.reason = reason; }
    public String getReferenceType() { return referenceType; }
    public void setReferenceType(String referenceType) { this.referenceType = referenceType; }
    public Long getReferenceId() { return referenceId; }
    public void setReferenceId(Long referenceId) { this.referenceId = referenceId; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
