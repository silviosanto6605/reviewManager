package com.silviosanto.reviewManager.repository;

import com.silviosanto.reviewManager.model.Album;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface AlbumRepository extends JpaRepository<Album,Long> {
    @Query("""
        SELECT a FROM Album a
        LEFT JOIN a.genre g
        WHERE (:genre IS NULL OR LOWER(g.name) = LOWER(:genre))
          AND (:minMark IS NULL OR a.mark >= :minMark)
          AND (:search IS NULL OR LOWER(a.albumName) LIKE LOWER(CONCAT('%', :search, '%'))
                             OR LOWER(a.artistName) LIKE LOWER(CONCAT('%', :search, '%')))
    """)
    Page<Album> findByFilters(
            @Param("genre") String genre,
            @Param("minMark") Double minMark,
            @Param("search") String search,
            Pageable pageable
    );

}
