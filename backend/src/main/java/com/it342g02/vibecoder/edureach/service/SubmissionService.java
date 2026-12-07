package com.it342g02.vibecoder.edureach.service;

import com.it342g02.vibecoder.edureach.dto.SubmissionDto;
import com.it342g02.vibecoder.edureach.entity.Assessment;
import com.it342g02.vibecoder.edureach.entity.Submission;
import com.it342g02.vibecoder.edureach.entity.User;
import com.it342g02.vibecoder.edureach.exception.ResourceNotFoundException;
import com.it342g02.vibecoder.edureach.repository.AssessmentRepository;
import com.it342g02.vibecoder.edureach.repository.SubmissionRepository;
import com.it342g02.vibecoder.edureach.repository.UserRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class SubmissionService {

    private final SubmissionRepository submissionRepository;
    private final AssessmentRepository assessmentRepository;
    private final UserRepository userRepository;
    private final AccessService access;

    public SubmissionService(SubmissionRepository submissionRepository, AssessmentRepository assessmentRepository, UserRepository userRepository, AccessService access) {
        this.submissionRepository = submissionRepository;
        this.assessmentRepository = assessmentRepository;
        this.userRepository = userRepository;
        this.access = access;
    }

    public List<SubmissionDto> findAll(Long assessmentId, Long userId) {
        List<Submission> list;
        if (assessmentId != null && userId != null) {
            list = submissionRepository.findByAssessmentIdAndUserId(assessmentId, userId);
        } else if (assessmentId != null) {
            list = submissionRepository.findByAssessmentId(assessmentId);
        } else if (userId != null) {
            list = submissionRepository.findByUserId(userId);
        } else {
            list = submissionRepository.findAll();
        }
        return list.stream().filter(e -> access.isSelfOrCourseStaff(e.getUser(), e.getAssessment().getModule().getCourse())).map(this::toDto).toList();
    }

    public SubmissionDto findById(Long id) {
        Submission e = get(id);
        if (!(access.isSelfOrCourseStaff(e.getUser(), e.getAssessment().getModule().getCourse()))) {
            throw new ResourceNotFoundException("Submission not found with id " + id);
        }
        return toDto(e);
    }

    @Transactional
    public SubmissionDto create(SubmissionDto dto) {
        Submission entity = new Submission();
        apply(entity, dto);
        access.requireOwnerOrAdmin(entity.getAssessment().getModule().getCourse().getInstructor());
        Submission saved = submissionRepository.save(entity);
        return toDto(saved);
    }

    @Transactional
    public SubmissionDto update(Long id, SubmissionDto dto) {
        Submission entity = get(id);
        access.requireOwnerOrAdmin(entity.getAssessment().getModule().getCourse().getInstructor());
        apply(entity, dto);
        access.requireOwnerOrAdmin(entity.getAssessment().getModule().getCourse().getInstructor());
        return toDto(submissionRepository.save(entity));
    }

    @Transactional
    public void delete(Long id) {
        Submission entity = get(id);
        access.requireOwnerOrAdmin(entity.getAssessment().getModule().getCourse().getInstructor());
        submissionRepository.delete(entity);
    }

    private Submission get(Long id) {
        return submissionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Submission not found with id " + id));
    }

    private void apply(Submission e, SubmissionDto d) {
        if (d.assessmentId() != null) {
            e.setAssessment(assessmentRepository.findById(d.assessmentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Assessment not found with id " + d.assessmentId())));
        }
        if (d.userId() != null) {
            e.setUser(userRepository.findById(d.userId())
                    .orElseThrow(() -> new ResourceNotFoundException("User not found with id " + d.userId())));
        }
        if (d.score() != null) {
            e.setScore(d.score());
        }
        if (d.submittedAt() != null) {
            e.setSubmittedAt(d.submittedAt());
        }
        if (d.status() != null) {
            e.setStatus(d.status());
        }
        if (d.feedback() != null) {
            e.setFeedback(d.feedback());
        }
        if (d.gradedAt() != null) {
            e.setGradedAt(d.gradedAt());
        }
        if (d.gradedById() != null) {
            e.setGradedBy(userRepository.findById(d.gradedById())
                    .orElseThrow(() -> new ResourceNotFoundException("User not found with id " + d.gradedById())));
        }
    }

    private SubmissionDto toDto(Submission e) {
        return new SubmissionDto(
                e.getId(),
                e.getAssessment().getId(),
                e.getUser().getId(),
                e.getScore(),
                e.getSubmittedAt(),
                e.getStatus(),
                e.getFeedback(),
                e.getGradedAt(),
                e.getGradedBy() == null ? null : e.getGradedBy().getId(),
                e.getUser().getFullName(),
                e.getAssessment().getTitle(),
                e.getGradedBy() == null ? null : e.getGradedBy().getFullName());
    }
}
