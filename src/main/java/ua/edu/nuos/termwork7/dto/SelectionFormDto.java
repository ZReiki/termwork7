package ua.edu.nuos.termwork7.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class SelectionFormDto {

    @NotNull(message = "Оберіть період розподілу")
    private Long periodId;

    @NotNull(message = "Оберіть наукового керівника")
    private Long teacherId;

    @NotBlank(message = "Оберіть спосіб подання заявки")
    private String selectionMode = "LIST"; // LIST | CUSTOM | SUPERVISOR_ONLY

    private Long topicId;

    @Size(max = 500, message = "Назва теми не може перевищувати 500 символів")
    private String proposedTitle;

    public Long getPeriodId() { return periodId; }
    public void setPeriodId(Long periodId) { this.periodId = periodId; }
    public Long getTeacherId() { return teacherId; }
    public void setTeacherId(Long teacherId) { this.teacherId = teacherId; }
    public String getSelectionMode() { return selectionMode; }
    public void setSelectionMode(String selectionMode) { this.selectionMode = selectionMode; }
    public Long getTopicId() { return topicId; }
    public void setTopicId(Long topicId) { this.topicId = topicId; }
    public String getProposedTitle() { return proposedTitle; }
    public void setProposedTitle(String proposedTitle) { this.proposedTitle = proposedTitle; }
}
