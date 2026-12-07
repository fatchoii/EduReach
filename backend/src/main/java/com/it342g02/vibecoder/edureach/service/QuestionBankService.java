package com.it342g02.vibecoder.edureach.service;

import com.it342g02.vibecoder.edureach.dto.QuestionBankDto;
import com.it342g02.vibecoder.edureach.entity.Assessment;
import com.it342g02.vibecoder.edureach.entity.QuestionBank;
import com.it342g02.vibecoder.edureach.exception.ResourceNotFoundException;
import com.it342g02.vibecoder.edureach.repository.AssessmentRepository;
import com.it342g02.vibecoder.edureach.repository.QuestionBankRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class QuestionBankService {

    private final QuestionBankRepository questionBankRepository;
    private final AssessmentRepository assessmentRepository;
    private final AccessService access;

    public QuestionBankService(QuestionBankRepository questionBankRepository, AssessmentRepository assessmentRepository, AccessService access) {
        this.questionBankRepository = questionBankRepository;
        this.assessmentRepository = assessmentRepository;
        this.access = access;
    }

    public List<QuestionBankDto> findAll(Long assessmentId, Long moduleId) {
        List<QuestionBank> list;
        if (assessmentId != null && moduleId != null) {
            list = questionBankRepository.findByAssessmentIdAndAssessmentModuleId(assessmentId, moduleId);
        } else if (assessmentId != null) {
            list = questionBankRepository.findByAssessmentId(assessmentId);
        } else if (moduleId != null) {
            list = questionBankRepository.findByAssessmentModuleId(moduleId);
        } else {
            list = questionBankRepository.findAll();
        }
        return list.stream().filter(e -> access.isCourseStaff(e.getAssessment().getModule().getCourse())).map(this::toDto).toList();
    }

    public QuestionBankDto findById(Long id) {
        QuestionBank e = get(id);
        if (!(access.isCourseStaff(e.getAssessment().getModule().getCourse()))) {
            throw new ResourceNotFoundException("QuestionBank not found with id " + id);
        }
        return toDto(e);
    }

    @Transactional
    public QuestionBankDto create(QuestionBankDto dto) {
        QuestionBank entity = new QuestionBank();
        apply(entity, dto);
        access.requireOwnerOrAdmin(entity.getAssessment().getModule().getCourse().getInstructor());
        QuestionBank saved = questionBankRepository.save(entity);
        return toDto(saved);
    }

    @Transactional
    public QuestionBankDto update(Long id, QuestionBankDto dto) {
        QuestionBank entity = get(id);
        access.requireOwnerOrAdmin(entity.getAssessment().getModule().getCourse().getInstructor());
        apply(entity, dto);
        access.requireOwnerOrAdmin(entity.getAssessment().getModule().getCourse().getInstructor());
        return toDto(questionBankRepository.save(entity));
    }

    @Transactional
    public void delete(Long id) {
        QuestionBank entity = get(id);
        access.requireOwnerOrAdmin(entity.getAssessment().getModule().getCourse().getInstructor());
        questionBankRepository.delete(entity);
    }

    private QuestionBank get(Long id) {
        return questionBankRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("QuestionBank not found with id " + id));
    }

    private void apply(QuestionBank e, QuestionBankDto d) {
        if (d.assessmentId() != null) {
            e.setAssessment(assessmentRepository.findById(d.assessmentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Assessment not found with id " + d.assessmentId())));
        }
        if (d.questionText() != null) {
            e.setQuestionText(d.questionText());
        }
        if (d.questionType() != null) {
            e.setQuestionType(d.questionType());
        }
        if (d.options() != null) {
            e.setOptions(d.options());
        }
        if (d.points() != null) {
            e.setPoints(d.points());
        }
        if (d.correctAnswer() != null) {
            e.setCorrectAnswer(d.correctAnswer());
        }
        if (d.difficulty() != null) {
            e.setDifficulty(d.difficulty());
        }
    }

    private QuestionBankDto toDto(QuestionBank e) {
        return new QuestionBankDto(
                e.getId(),
                e.getAssessment().getId(),
                e.getQuestionText(),
                e.getQuestionType(),
                e.getOptions(),
                e.getPoints(),
                e.getCorrectAnswer(),
                e.getDifficulty(),
                e.getAssessment().getTitle());
    }
}
