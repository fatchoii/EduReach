package com.it342g02.vibecoder.edureach.service;

import com.it342g02.vibecoder.edureach.entity.Course;
import com.it342g02.vibecoder.edureach.entity.Enrollment;
import com.it342g02.vibecoder.edureach.entity.Role;
import com.it342g02.vibecoder.edureach.entity.User;
import com.it342g02.vibecoder.edureach.repository.EnrollmentRepository;
import com.it342g02.vibecoder.edureach.repository.ParentStudentRepository;
import com.it342g02.vibecoder.edureach.repository.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Decides who may see or change what. The URL rules in SecurityConfig only look at the role;
 * this class checks the individual record (is this instructor the owner of that course, is this
 * learner enrolled, is this parent linked to that child).
 */
@Service
@Transactional(readOnly = true)
public class AccessService {

    private static final class Cached {
        final Authentication auth;
        final User user;

        Cached(Authentication auth, User user) {
            this.auth = auth;
            this.user = user;
        }
    }

    private final ThreadLocal<Cached> cached = new ThreadLocal<>();
    private final UserRepository userRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final ParentStudentRepository parentStudentRepository;

    public AccessService(UserRepository userRepository, EnrollmentRepository enrollmentRepository,
                         ParentStudentRepository parentStudentRepository) {
        this.userRepository = userRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.parentStudentRepository = parentStudentRepository;
    }

    // ---- who is asking

    public User currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || "anonymousUser".equals(authentication.getName())) {
            throw new AccessDeniedException("Please log in");
        }
        Cached hit = cached.get();
        if (hit != null && hit.auth == authentication) {
            return hit.user;
        }
        User user = userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new AccessDeniedException("Unknown user"));
        cached.set(new Cached(authentication, user));
        return user;
    }

    public boolean isAdmin() {
        return currentUser().getRole() == Role.ADMIN;
    }

    public boolean isSelf(User target) {
        return target != null && currentUser().getId().equals(target.getId());
    }

    // ---- courses and their content

    private boolean staffOf(User user, Course course) {
        if (user.getRole() == Role.ADMIN) {
            return true;
        }
        return user.getRole() == Role.INSTRUCTOR && course.getInstructor().getId().equals(user.getId());
    }

    /** True for an admin or for the instructor who owns the course. */
    public boolean isCourseStaff(Course course) {
        return staffOf(currentUser(), course);
    }

    public boolean isSelfOrCourseStaff(User target, Course course) {
        User user = currentUser();
        return (target != null && user.getId().equals(target.getId())) || staffOf(user, course);
    }

    /** Admins see every course, instructors see their own plus published ones, everyone else sees published ones. */
    public boolean canReadCourse(Course course) {
        User user = currentUser();
        if (user.getRole() == Role.ADMIN || "PUBLISHED".equals(course.getStatus())) {
            return true;
        }
        return user.getRole() == Role.INSTRUCTOR && course.getInstructor().getId().equals(user.getId());
    }

    /**
     * Lessons, modules, quizzes and live sessions: staff of the course always, learners only when
     * enrolled in a published course and the item itself is open (itemStatus equals openValue).
     */
    public boolean canReadContent(Course course, String itemStatus, String openValue) {
        User user = currentUser();
        if (user.getRole() == Role.ADMIN) {
            return true;
        }
        if (user.getRole() == Role.INSTRUCTOR) {
            return course.getInstructor().getId().equals(user.getId());
        }
        if (user.getRole() == Role.LEARNER) {
            if (!"PUBLISHED".equals(course.getStatus())) {
                return false;
            }
            if (openValue != null && !openValue.equals(itemStatus)) {
                return false;
            }
            return isEnrolled(user, course);
        }
        return false;
    }

    public boolean isEnrolled(User user, Course course) {
        for (Enrollment enrollment : enrollmentRepository.findByUserIdAndCourseId(user.getId(), course.getId())) {
            if (!"DROPPED".equals(enrollment.getStatus())) {
                return true;
            }
        }
        return false;
    }

    // ---- guards that throw (the API answers 403)

    public void requireAdmin() {
        if (!isAdmin()) {
            throw new AccessDeniedException("Only an administrator can do that");
        }
    }

    public void requireOwnerOrAdmin(User owner) {
        User user = currentUser();
        if (user.getRole() == Role.ADMIN) {
            return;
        }
        if (owner == null || !user.getId().equals(owner.getId())) {
            throw new AccessDeniedException("You can only change your own courses and their content");
        }
    }

    public void requireCourseStaff(Course course) {
        if (!isCourseStaff(course)) {
            throw new AccessDeniedException("You can only do that for your own courses");
        }
    }

    public void requireEnrolled(User user, Course course) {
        if (!isEnrolled(user, course)) {
            throw new AccessDeniedException("You are not enrolled in this course");
        }
    }

    /** Learners must be enrolled; the course's instructor and admins always pass. */
    public void requireEnrolledOrStaff(Course course) {
        User user = currentUser();
        if (staffOf(user, course)) {
            return;
        }
        if (user.getRole() == Role.LEARNER && isEnrolled(user, course)) {
            return;
        }
        throw new AccessDeniedException("You are not enrolled in this course");
    }

    /** A learner's own progress, or that of a child (parent), a student (their instructor), or anyone (admin). */
    public void requireCanViewStudent(Long studentId) {
        User user = currentUser();
        if (user.getRole() == Role.ADMIN || user.getId().equals(studentId)) {
            return;
        }
        if (user.getRole() == Role.PARENT
                && !parentStudentRepository.findByParentIdAndStudentId(user.getId(), studentId).isEmpty()) {
            return;
        }
        if (user.getRole() == Role.INSTRUCTOR) {
            for (Enrollment enrollment : enrollmentRepository.findByUserId(studentId)) {
                if (enrollment.getCourse().getInstructor().getId().equals(user.getId())) {
                    return;
                }
            }
        }
        throw new AccessDeniedException("You cannot view this learner's progress");
    }
}
