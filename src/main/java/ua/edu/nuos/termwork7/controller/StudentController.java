package ua.edu.nuos.termwork7.controller;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ua.edu.nuos.termwork7.entity.DistributionPeriod;
import ua.edu.nuos.termwork7.entity.Student;
import ua.edu.nuos.termwork7.security.AppUserDetails;
import ua.edu.nuos.termwork7.service.PeriodService;
import ua.edu.nuos.termwork7.service.SelectionService;

import java.util.HashMap;
import java.util.List;
import java.util.Map;


/**
 * Кабінет студента: відкриті періоди своєї групи, каталог керівників і тем, заявка та її статус.
 * Дві сторінки: список періодів групи і сторінка періоду з формою заявки.
 * Староста на сторінці періоду додатково бачить зведення групи.
 */
@Controller
@RequestMapping("/student")
public class StudentController {

    private final SelectionService selectionService;
    private final PeriodService periodService;

    public StudentController(SelectionService selectionService, PeriodService periodService) {
        this.selectionService = selectionService;
        this.periodService = periodService;
    }

    @GetMapping
    public String home(@AuthenticationPrincipal AppUserDetails me, Model model) {
        Student student = selectionService.currentStudent(me.getUserId());
        model.addAttribute("student", student);
        List<DistributionPeriod> periods = periodService.findGroupPeriods(student.getGroup().getId());
        Map<Long, String> myState = new HashMap<>();
        for (DistributionPeriod p : periods) {
            myState.put(p.getId(), selectionService.studentState(p.getId(), student.getId()));
        }
        model.addAttribute("periods", periods);
        model.addAttribute("myState", myState);
        return "student/home";
    }

    /** Сторінка періоду: моя робота або заявки, вільні місця керівників, вільні теми, форма заявки. */
    @GetMapping("/periods/{id}")
    public String period(@AuthenticationPrincipal AppUserDetails me, @PathVariable Long id, Model model) {
        Student student = selectionService.currentStudent(me.getUserId());
        DistributionPeriod period = periodService.findPeriod(id);
        if (!period.getGroup().getId().equals(student.getGroup().getId())) {
            throw new AccessDeniedException("Це період іншої групи");
        }
        model.addAttribute("period", period);
        model.addAttribute("work", selectionService.findStudentWork(id, student.getId()).orElse(null));
        model.addAttribute("selections", selectionService.findStudentSelections(id, student.getId()));
        model.addAttribute("quotas", periodService.findQuotas(id));
        model.addAttribute("topics", periodService.findFreeTopics(id));
        // староста бачить на цій же сторінці зведення своєї групи
        if (me.isHeadman()) {
            model.addAttribute("groupRows", periodService.buildDistribution(id));
        }
        return "student/period";
    }

    /** mode: LIST — тема зі списку, CUSTOM — власна тема, SUPERVISOR — лише керівник. */
    @PostMapping("/periods/{id}/selections")
    public String submit(@AuthenticationPrincipal AppUserDetails me, @PathVariable Long id,
                         @RequestParam String mode,
                         @RequestParam(required = false) Long topicId,
                         @RequestParam(required = false) Long teacherId,
                         @RequestParam(required = false) String proposedTitle,
                         RedirectAttributes flash) {
        switch (mode) {
            case "LIST" -> {
                if (topicId == null) {
                    throw new IllegalArgumentException("Оберіть тему зі списку");
                }
                selectionService.submit(me.getUserId(), id, null, topicId, null);
            }
            case "CUSTOM" -> {
                if (proposedTitle == null || proposedTitle.isBlank()) {
                    throw new IllegalArgumentException("Введіть назву власної теми");
                }
                selectionService.submit(me.getUserId(), id, teacherId, null, proposedTitle);
            }
            default -> selectionService.submit(me.getUserId(), id, teacherId, null, null);
        }
        flash.addFlashAttribute("successMessage", "Заявку подано на розгляд");
        return "redirect:/student/periods/" + id;
    }

    @PostMapping("/selections/{selectionId}/cancel")
    public String cancel(@AuthenticationPrincipal AppUserDetails me, @PathVariable Long selectionId,
                         @RequestParam Long periodId, RedirectAttributes flash) {
        selectionService.cancel(me.getUserId(), selectionId);
        flash.addFlashAttribute("successMessage", "Заявку скасовано");
        return "redirect:/student/periods/" + periodId;
    }
}
