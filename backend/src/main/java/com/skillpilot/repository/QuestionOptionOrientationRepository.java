package com.skillpilot.repository;

import com.skillpilot.entity.QuestionOptionOrientation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface QuestionOptionOrientationRepository extends JpaRepository<QuestionOptionOrientation, String> {

    @Query("SELECT o FROM QuestionOptionOrientation o JOIN FETCH o.option opt JOIN FETCH opt.question")
    List<QuestionOptionOrientation> findAllWithOptionAndQuestion();
}
