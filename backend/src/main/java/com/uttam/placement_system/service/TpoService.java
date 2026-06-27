package com.uttam.placement_system.service;

import com.uttam.placement_system.model.*;
import com.uttam.placement_system.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.beans.factory.annotation.Value;
import java.io.IOException;
import java.nio.file.*;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class TpoService {

    @Autowired private StudentRepository     studentRepo;
    @Autowired private CompanyRepository     companyRepo;
    @Autowired private JobRepository         jobRepo;
    @Autowired private ApplicationRepository appRepo;
    @Autowired private TpoRepository         tpoRepo;
    @Autowired private NoticeRepository      noticeRepo;

    @Value("${app.upload.dir}")
    private String uploadDir;
    @Autowired private EmailService          emailService;

    // ===== STUDENTS =====
    public List<Map<String, Object>> getAllStudents(String status) {
        List<Student> students;
        if (status != null && !status.isBlank())
            students = studentRepo.findByApprovalStatus(Student.ApprovalStatus.valueOf(status.toUpperCase()));
        else
            students = studentRepo.findAll();

        return students.stream().map(s -> {
            Map<String, Object> dto = new java.util.LinkedHashMap<>();
            dto.put("id",             s.getId());
            dto.put("name",           s.getName());
            dto.put("email",          s.getEmail());
            dto.put("phone",          s.getPhone());
            dto.put("branch",         s.getBranch());
            dto.put("cgpa",           s.getCgpa());
            dto.put("graduationYear", s.getGraduationYear());
            dto.put("skills",         s.getSkills());
            dto.put("resumeUrl",      s.getResumeUrl());
            dto.put("photoUrl",       s.getPhotoUrl());
            dto.put("linkedinUrl",    s.getLinkedinUrl());
            dto.put("approvalStatus", s.getApprovalStatus());
            dto.put("createdAt",      s.getCreatedAt());

            // Find placed company from applications
            List<Application> apps = appRepo.findByStudentId(s.getId());
            String placedCompany = apps.stream()
                    .filter(a -> a.getStatus() == Application.ApplicationStatus.PLACED)
                    .map(a -> a.getJob() != null && a.getJob().getCompany() != null
                            ? a.getJob().getCompany().getName() : null)
                    .filter(java.util.Objects::nonNull)
                    .findFirst()
                    .orElse(null);
            dto.put("placedCompany", placedCompany);

            return dto;
        }).collect(java.util.stream.Collectors.toList());
    }

    public Student approveStudent(Long id) {
        Student s = studentRepo.findById(id).orElseThrow(() -> new RuntimeException("Student not found"));
        s.setApprovalStatus(Student.ApprovalStatus.APPROVED);
        studentRepo.save(s);
        // Notify student
        emailService.sendAccountApproved(s.getEmail(), s.getName(), "Student");
        return s;
    }

    public Student rejectStudent(Long id) {
        Student s = studentRepo.findById(id).orElseThrow(() -> new RuntimeException("Student not found"));
        s.setApprovalStatus(Student.ApprovalStatus.REJECTED);
        studentRepo.save(s);
        // Notify student
        emailService.sendAccountRejected(s.getEmail(), s.getName(), "Student");
        return s;
    }

    public void deleteStudent(Long id) {
        if (!studentRepo.existsById(id)) throw new RuntimeException("Student not found");
        studentRepo.deleteById(id);
    }

    // ===== COMPANIES =====
    public List<Company> getAllCompanies(String status) {
        if (status != null && !status.isBlank())
            return companyRepo.findByApprovalStatus(Company.ApprovalStatus.valueOf(status.toUpperCase()));
        return companyRepo.findAll();
    }

    public Company approveCompany(Long id) {
        Company c = companyRepo.findById(id).orElseThrow(() -> new RuntimeException("Company not found"));
        c.setApprovalStatus(Company.ApprovalStatus.APPROVED);
        companyRepo.save(c);
        // Notify company
        emailService.sendAccountApproved(c.getEmail(), c.getName(), "Company");
        return c;
    }

    public Company rejectCompany(Long id) {
        Company c = companyRepo.findById(id).orElseThrow(() -> new RuntimeException("Company not found"));
        c.setApprovalStatus(Company.ApprovalStatus.REJECTED);
        companyRepo.save(c);
        // Notify company
        emailService.sendAccountRejected(c.getEmail(), c.getName(), "Company");
        return c;
    }

    public void deleteCompany(Long id) {
        if (!companyRepo.existsById(id)) throw new RuntimeException("Company not found");
        companyRepo.deleteById(id);
    }

    // ===== JOBS =====
    public List<Job> getAllJobs() {
        return jobRepo.findAll();
    }

    public Job approveJob(Long id) {
        Job job = jobRepo.findById(id).orElseThrow(() -> new RuntimeException("Job not found"));
        job.setTpoApproved(true);
        return jobRepo.save(job);
    }

    public Job closeJob(Long id) {
        Job job = jobRepo.findById(id).orElseThrow(() -> new RuntimeException("Job not found"));
        job.setStatus(Job.JobStatus.CLOSED);
        return jobRepo.save(job);
    }

    public void deleteJob(Long id) {
        if (!jobRepo.existsById(id)) throw new RuntimeException("Job not found");
        jobRepo.deleteById(id);
    }

    // ===== APPLICATIONS =====
    public List<Application> getAllApplications() {
        return appRepo.findAll();
    }

    // ===== NOTICES =====

    public List<Map<String, Object>> getAllNotices() {
        return noticeRepo.findAllWithDetails().stream().map(n -> {
            Map<String, Object> dto = new LinkedHashMap<>();
            dto.put("id",          n.getId());
            dto.put("title",       n.getTitle());
            dto.put("content",     n.getContent());
            dto.put("type",        n.getType());
            dto.put("companyId",   n.getCompany() != null ? n.getCompany().getId()   : null);
            dto.put("companyName", n.getCompany() != null ? n.getCompany().getName() : null);
            dto.put("postedBy",       n.getPostedBy() != null ? n.getPostedBy().getName() : "TPO");
            dto.put("attachmentUrl",  n.getAttachmentUrl());
            dto.put("attachmentName", n.getAttachmentName());
            dto.put("createdAt",      n.getCreatedAt());
            return dto;
        }).collect(Collectors.toList());
    }

    @Transactional
    public Map<String, Object> createNotice(Long tpoId, String title, String content,
                                            String typeStr, Long companyId,
                                            MultipartFile attachment) throws IOException {
        if (title == null || title.isBlank()) throw new RuntimeException("Notice title is required");
        if (content == null || content.isBlank()) throw new RuntimeException("Notice content is required");
        if (typeStr == null || typeStr.isBlank()) typeStr = "GENERAL";

        Notice notice = Notice.builder()
                .title(title.trim())
                .content(content.trim())
                .type(Notice.NoticeType.valueOf(typeStr.toUpperCase()))
                .build();

        if (tpoId != null) tpoRepo.findById(tpoId).ifPresent(notice::setPostedBy);
        if (companyId != null) companyRepo.findById(companyId).ifPresent(notice::setCompany);

        // Handle optional file attachment
        if (attachment != null && !attachment.isEmpty()) {
            String originalName = attachment.getOriginalFilename() != null
                    ? attachment.getOriginalFilename() : "attachment";
            // Sanitise filename
            String safeName = originalName.replaceAll("[^a-zA-Z0-9._-]", "_");
            String filename  = "notice_" + System.currentTimeMillis() + "_" + safeName;

            Path dir = Paths.get(uploadDir, "notices");
            Files.createDirectories(dir);
            Files.copy(attachment.getInputStream(), dir.resolve(filename),
                    StandardCopyOption.REPLACE_EXISTING);

            notice.setAttachmentUrl("/uploads/notices/" + filename);
            notice.setAttachmentName(originalName);
        }

        Notice saved = noticeRepo.save(notice);
        return buildNoticeDto(saved);
    }

    private Map<String, Object> buildNoticeDto(Notice saved) {
        Map<String, Object> dto = new LinkedHashMap<>();
        dto.put("id",             saved.getId());
        dto.put("title",          saved.getTitle());
        dto.put("content",        saved.getContent());
        dto.put("type",           saved.getType());
        dto.put("companyName",    saved.getCompany()  != null ? saved.getCompany().getName()  : null);
        dto.put("postedBy",       saved.getPostedBy() != null ? saved.getPostedBy().getName() : "TPO");
        dto.put("attachmentUrl",  saved.getAttachmentUrl());
        dto.put("attachmentName", saved.getAttachmentName());
        dto.put("createdAt",      saved.getCreatedAt());
        return dto;
    }

    @Transactional
    public void deleteNotice(Long noticeId) {
        if (!noticeRepo.existsById(noticeId)) throw new RuntimeException("Notice not found");
        noticeRepo.deleteById(noticeId);
    }

    // ===== ANALYTICS =====
    public Map<String, Object> getAnalytics() {
        long totalStudents     = studentRepo.count();
        long pendingStudents   = studentRepo.countPending();
        long approvedStudents  = studentRepo.findByApprovalStatus(Student.ApprovalStatus.APPROVED).size();
        long totalCompanies    = companyRepo.count();
        long pendingCompanies  = companyRepo.countByApprovalStatus(Company.ApprovalStatus.PENDING);
        long approvedCompanies = companyRepo.countByApprovalStatus(Company.ApprovalStatus.APPROVED);
        long activeJobs        = jobRepo.countByStatus(Job.JobStatus.ACTIVE);
        long totalJobs         = jobRepo.count();
        long totalApplications = appRepo.count();
        long placedStudents    = appRepo.countPlacedStudents();

        Map<String, Long> appsByStatus = new LinkedHashMap<>();
        for (Object[] row : appRepo.countByStatusGrouped())
            appsByStatus.put(row[0].toString(), (Long) row[1]);

        Map<String, Long> placedByBranch = new LinkedHashMap<>();
        for (Object[] row : appRepo.countPlacedByBranch()) {
            String branch = row[0] != null ? row[0].toString() : "Unknown";
            placedByBranch.put(branch, (Long) row[1]);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("totalStudents",        totalStudents);
        result.put("pendingStudents",      pendingStudents);
        result.put("approvedStudents",     approvedStudents);
        result.put("totalCompanies",       totalCompanies);
        result.put("pendingCompanies",     pendingCompanies);
        result.put("approvedCompanies",    approvedCompanies);
        result.put("activeJobs",           activeJobs);
        result.put("totalJobs",            totalJobs);
        result.put("totalApplications",    totalApplications);
        result.put("placedStudents",       placedStudents);
        result.put("applicationsByStatus", appsByStatus);
        result.put("placedByBranch",       placedByBranch);
        return result;
    }
}