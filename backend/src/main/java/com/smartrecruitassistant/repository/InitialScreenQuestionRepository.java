package com.smartrecruitassistant.repository;

import com.smartrecruitassistant.entity.InitialScreenQuestion;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InitialScreenQuestionRepository extends JpaRepository<InitialScreenQuestion, Long> {
    List<InitialScreenQuestion> findBySessionIdOrderByQuestionIndexAsc(Long sessionId);
    Optional<InitialScreenQuestion> findBySessionIdAndQuestionIndex(Long sessionId, int questionIndex);
}
