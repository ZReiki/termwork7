package ua.edu.nuos.termwork7.controller;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ua.edu.nuos.termwork7.entity.DistributionPeriod;
import ua.edu.nuos.termwork7.entity.WorkType;
import ua.edu.nuos.termwork7.security.AppUserDetails;
import ua.edu.nuos.termwork7.service.*;

import java.io.IOException;
import java.time.LocalDate;

/**
 * Кабінет викладача (куратор працює тут же). Дві сторінки:
 * «Мої періоди» — список періодів, форма нового періоду і мої студенти;
 * сторінка періоду з вкладками «Заявки», «Теми», «Місця» (лише ВКР) і «Розподіл».
 * Сторінку періоду відкриває лише його власник.
 */
@Controller
@RequestMapping("/teacher")
public class TeacherController {

    private final PeriodService periodService;
    private final SelectionService selectionService;
    private final GroupService groupService;
    private final UserService userService;
    private final ExportService exportService;

    public TeacherController(PeriodService periodService, SelectionService selectionService,
                             GroupService groupService, UserService userService, ExportService exportService) {
        this.periodService = periodService;
        this.selectionService = selectionService;
        this.groupService = groupService;
        this.userService = userService;
        this.exportService = exportService;
    }

    // ---------- сторінка «Мої періоди» ----------

    @GetMapping("/periods")
    public String periods(@AuthenticationPrincipal AppUserDetails me, Model model) {
        model.addAttribute("periods", periodService.findManagedPeriods(me.getUserId()));
        model.addAttribute("works", selectionService.findTeacherWorks(me.getUserId()));
        model.addAttribute("groups", groupService.findAllGroups());
        model.addAttribute("curatorGroups", groupService.findCuratorGroups(me.getUserId()));
        return "teacher/periods";
    }

    /** Новий період: курсова (будь-який викладач) або ВКР (лише куратор своєї групи). */
    @PostMapping("/periods")
    public String create(@AuthenticationPrincipal AppUserDetails me, @RequestParam WorkType workType,
                         @RequestParam Long groupId, @RequestParam String title, @RequestParam String academicYear,
                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
                         RedirectAttributes flash) {
        DistributionPeriod period = periodService.createPeriod(me.getUserId(), groupId, workType, title,
                academicYear, startDate.atStartOfDay(), endDate.atTime(23, 59));
        if (workType == WorkType.QUALIFICATION) {
            flash.addFlashAttribute("successMessage", "Період відкрито. Вкажіть, скільки місць має кожен керівник");
            return "redirect:/teacher/periods/" + period.getId() + "?tab=seats";
        }
        flash.addFlashAttribute("successMessage", "Період відкрито. Додайте теми, і студенти зможуть їх обирати");
        return "redirect:/teacher/periods/" + period.getId() + "?tab=topics";
    }

    // ---------- сторінка періоду з вкладками ----------

    @GetMapping("/periods/{id}")
    public String period(@AuthenticationPrincipal AppUserDetails me, @PathVariable Long id,
                         @RequestParam(defaultValue = "requests") String tab, Model model) {
        DistributionPeriod period = periodService.findManagedPeriod(me.getUserId(), id);
        model.addAttribute("period", period);
        model.addAttribute("tab", tab);
        model.addAttribute("pending", selectionService.findPending(id));
        model.addAttribute("topics", periodService.findTopics(id));
        model.addAttribute("freeTopics", periodService.findFreeTopics(id));
        model.addAttribute("quotas", periodService.findQuotas(id));
        model.addAttribute("rows", periodService.buildDistribution(id));
        model.addAttribute("teachers", userService.findAllTeachers());
        return "teacher/period";
    }

    @PostMapping("/periods/{id}/close")
    public String close(@AuthenticationPrincipal AppUserDetails me, @PathVariable Long id, RedirectAttributes flash) {
        periodService.closePeriod(me.getUserId(), id);
        flash.addFlashAttribute("successMessage", "Період закрито");
        return "redirect:/teacher/periods/" + id + "?tab=table";
    }

    /** Вкладка «Заявки». */
    @PostMapping("/periods/{id}/selections/{selectionId}/accept")
    public String accept(@AuthenticationPrincipal AppUserDetails me, @PathVariable Long id,
                         @PathVariable Long selectionId, RedirectAttributes flash) {
        selectionService.accept(me.getUserId(), selectionId);
        flash.addFlashAttribute("successMessage", "Заявку прийнято, студента закріплено");
        return "redirect:/teacher/periods/" + id;
    }

    @PostMapping("/periods/{id}/selections/{selectionId}/reject")
    public String reject(@AuthenticationPrincipal AppUserDetails me, @PathVariable Long id,
                         @PathVariable Long selectionId, @RequestParam String reason, RedirectAttributes flash) {
        selectionService.reject(me.getUserId(), selectionId, reason);
        flash.addFlashAttribute("successMessage", "Заявку відхилено");
        return "redirect:/teacher/periods/" + id;
    }

    /** Вкладка «Теми». */
    @PostMapping("/periods/{id}/topics")
    public String addTopic(@AuthenticationPrincipal AppUserDetails me, @PathVariable Long id,
                           @RequestParam(required = false) Long teacherId, @RequestParam String title,
                           @RequestParam(required = false) String description, RedirectAttributes flash) {
        periodService.addTopic(me.getUserId(), id, teacherId, title, description);
        flash.addFlashAttribute("successMessage", "Тему додано");
        return "redirect:/teacher/periods/" + id + "?tab=topics";
    }

    @PostMapping("/periods/{id}/topics/{topicId}/archive")
    public String archiveTopic(@AuthenticationPrincipal AppUserDetails me, @PathVariable Long id,
                               @PathVariable Long topicId, RedirectAttributes flash) {
        periodService.archiveTopic(me.getUserId(), topicId);
        flash.addFlashAttribute("successMessage", "Тему перенесено в архів");
        return "redirect:/teacher/periods/" + id + "?tab=topics";
    }

    /** Вкладка «Місця» (ВКР): куратор задає кількість місць кожного керівника. */
    @PostMapping("/periods/{id}/seats")
    public String setSeats(@AuthenticationPrincipal AppUserDetails me, @PathVariable Long id,
                           @RequestParam Long teacherId, @RequestParam Integer maxStudents, RedirectAttributes flash) {
        periodService.setQuota(me.getUserId(), id, teacherId, maxStudents);
        flash.addFlashAttribute("successMessage", "Кількість місць збережено");
        return "redirect:/teacher/periods/" + id + "?tab=seats";
    }

    /** Вкладка «Розподіл»: закріпити студента без заявки. */
    @PostMapping("/periods/{id}/assign")
    public String assign(@AuthenticationPrincipal AppUserDetails me, @PathVariable Long id,
                         @RequestParam Long studentId, @RequestParam(required = false) Long teacherId,
                         @RequestParam(required = false) Long topicId,
                         @RequestParam(required = false) String newTopicTitle, RedirectAttributes flash) {
        periodService.assignManually(me.getUserId(), id, studentId, teacherId, topicId, newTopicTitle);
        flash.addFlashAttribute("successMessage", "Студента закріплено");
        return "redirect:/teacher/periods/" + id + "?tab=table";
    }

    /** Експорт списків у форматах .csv та .xlsx */
    @GetMapping("/periods/{id}/export.csv")
    public ResponseEntity<byte[]> exportCsv(@AuthenticationPrincipal AppUserDetails me, @PathVariable Long id) {
        periodService.findManagedPeriod(me.getUserId(), id);
        byte[] file = exportService.toCsv(periodService.buildDistribution(id));
        return download(file, "rozpodil-" + id + ".csv", "text/csv; charset=UTF-8");
    }

    @GetMapping("/periods/{id}/export.xlsx")
    public ResponseEntity<byte[]> exportXlsx(@AuthenticationPrincipal AppUserDetails me, @PathVariable Long id)
            throws IOException {
        periodService.findManagedPeriod(me.getUserId(), id);
        byte[] file = exportService.toXlsx(periodService.buildDistribution(id));
        return download(file, "rozpodil-" + id + ".xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
    }

    private ResponseEntity<byte[]> download(byte[] file, String fileName, String contentType) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + fileName + "\"")
                .contentType(MediaType.parseMediaType(contentType))
                .body(file);
    }
}
