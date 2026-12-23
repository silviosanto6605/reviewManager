package com.silviosanto.reviewManager.repository;

import com.silviosanto.reviewManager.model.Album;
import com.silviosanto.reviewManager.model.ReleaseSource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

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

    long countByReleaseDateNotNull();

    long countByReleaseSource(ReleaseSource source);

    /** Prima i più recenti: sono quelli che l'utente ha appena aggiunto. */
    @Query("SELECT a.id FROM Album a WHERE a.releaseDate IS NULL AND a.releaseSource IS NULL ORDER BY a.id DESC")
    List<Long> findIdsWithoutRelease();

    @Query("SELECT a.id FROM Album a WHERE a.releaseSource = :source")
    List<Long> findIdsByReleaseSource(@Param("source") ReleaseSource source);

    @Query("SELECT a.id FROM Album a WHERE a.coverColor IS NULL AND a.urlCover IS NOT NULL AND a.urlCover <> '' ORDER BY a.id DESC")
    List<Long> findIdsWithoutCoverColor();

    // Aggiornamenti mirati: salvare l'intero album potrebbe annullare una modifica fatta nel frattempo.

    @Modifying
    @Transactional
    @Query("""
        UPDATE Album a SET a.releaseDate = :date, a.releaseSource = :source
        WHERE a.id = :id AND a.albumName = :name AND a.artistName = :artist
          AND (a.releaseSource = :previous OR (:previous IS NULL AND a.releaseSource IS NULL))
    """)
    void saveRelease(@Param("id") Long id, @Param("name") String name, @Param("artist") String artist,
                     @Param("previous") ReleaseSource previous, @Param("date") String date, @Param("source") ReleaseSource source);

    @Modifying
    @Transactional
    @Query("UPDATE Album a SET a.coverColor = :color WHERE a.id = :id AND a.urlCover = :url")
    void saveCoverColor(@Param("id") Long id, @Param("url") String url, @Param("color") String color);

    @Modifying
    @Transactional
    @Query("UPDATE Album a SET a.releaseSource = NULL WHERE a.releaseSource = com.silviosanto.reviewManager.model.ReleaseSource.NOT_FOUND")
    void forgetReleasesNotFound();

    @Modifying
    @Transactional
    @Query("UPDATE Album a SET a.coverColor = NULL WHERE a.coverColor = :none")
    void forgetMissingColors(@Param("none") String none);

}
