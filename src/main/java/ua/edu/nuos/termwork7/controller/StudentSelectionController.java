package ua.edu.nuos.termwork7.controller;

import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ua.edu.nuos.termwork7.dto.SelectionFormDto;
import ua.edu.nuos.termwork7.repository.DistributionPeriodRepository;
import ua.edu.nuos.termwork7.repository.StudentRepository;
import ua.edu.nuos.termwork7.repository.TeacherRepository;
import ua.edu.nuos.termwork7.repository.TopicRepository;
import ua.edu.nuos.termwork7.security.CustomUserDetails;
import ua.edu.nuos.termwork7.service.SelectionService;

@Controller
@RequestMapping("/student/selection")
public class StudentSelectionController {

    private final SelectionService selectionService;
    private final StudentRepository studentRepository;
    private final DistributionPeriodRepository periodRepository;
    private final TeacherRepository teacherRepository;
    private final TopicRepository topicRepository;

    public StudentSelectionController(
        SelectionService selectionService,
        StudentRepository studentRepository,
        DistributionPeriodRepository periodRepository,
        TeacherRepository teacherRepository,
        TopicRepository topicRepository
    ) {
        this.selectionService = selectionService;
        this.studentRepository = studentRepository;
        this.periodRepository = periodRepository;
        this.teacherRepository = teacherRepository;
        this.topicRepository = topicRepository;
    }

    @GetMapping
    public String showForm(@AuthenticationPrincipal CustomUserDetails principal, Model model) {
        studentRepository.findByUserId(principal.getUserId()).ifPresent(student -> {
            model.addAttribute("isHeadman", Boolean.TRUE.equals(student.getIsHeadman()));
            model.addAttribute("periods", periodRepository.findByGroupId(student.getGroup().getId()));
        });
        model.addAttribute("teachers", teacherRepository.findAll());
        model.addAttribute("topics", topicRepository.findAll());
        if (!model.containsAttribute("form")) {
            model.addAttribute("form", new SelectionFormDto());
        }
        return "student/selection-form";
    }

    @PostMapping
    public String submit(
        @AuthenticationPrincipal CustomUserDetails principal,
        @Valid @ModelAttribute("form") SelectionFormDto form,
        BindingResult bindingResult,
        Model model,
        RedirectAttributes redirectAttributes
    ) {
        if ("CUSTOM".equals(form.getSelectionMode()) &&
            (form.getProposedTitle() == null || form.getProposedTitle().trim().length() < 10)) {
            bindingResult.rejectValue("proposedTitle", "proposedTitle.short",
                "Введіть назву власної теми (не менше 10 символів)");
        }
        if ("LIST".equals(form.getSelectionMode()) && form.getTopicId() == null) {
            bindingResult.rejectValue("topicId", "topicId.required",
                "Оберіть вільну тему зі списку");
        }

        if (bindingResult.hasErrors()) {
            studentRepository.findByUserId(principal.getUserId()).ifPresent(student -> {
                model.addAttribute("isHeadman", Boolean.TRUE.equals(student.getIsHeadman()));
                model.addAttribute("periods", periodRepository.findByGroupId(student.getGroup().getId()));
            });
            model.addAttribute("teachers", teacherRepository.findAll());
            model.addAttribute("topics", topicRepository.findAll());
            return "student/selection-form";
        }

        try {
            Long topicArg = "LIST".equals(form.getSelectionMode()) ? form.getTopicId() : null;
            String titleArg = "CUSTOM".equals(form.getSelectionMode()) ? form.getProposedTitle() : null;

            selectionService.submitSelection(
                principal.getUserId(),
                form.getPeriodId(),
                form.getTeacherId(),
                topicArg,
                titleArg
            );
            redirectAttributes.addFlashAttribute("successMessage", "Заявку успішно подано на розгляд");
            return "redirect:/student/selection";
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/student/selection";
        }
    }
}
