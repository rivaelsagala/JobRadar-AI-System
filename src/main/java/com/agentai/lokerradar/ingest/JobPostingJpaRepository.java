package com.agentai.lokerradar.ingest;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JobPostingJpaRepository extends JpaRepository<JobPosting, Long> {

    List<JobPosting> findAllByOrderByIdDesc(Pageable pageable);

    @Query(value = """
            select p.* from job_posting p
            where p.prefilter_rejected = false
              and not exists (
                  select 1 from job_score s
                  where s.job_id = p.id
                    and s.profile_version = :profileVersion
                    and s.prompt_version = :promptVersion)
            order by p.first_seen_at desc
            limit :lim
            """, nativeQuery = true)
    List<JobPosting> findUnscored(
            @Param("lim") int limit,
            @Param("profileVersion") int profileVersion,
            @Param("promptVersion") String promptVersion);

    @Modifying
    @Query(value = "update job_posting set prefilter_rejected = false, prefiltered_at = null",
            nativeQuery = true)
    int resetPrefilterMarks();

    @Modifying
    @Query(value = "update job_posting set prefilter_rejected = true, prefiltered_at = :at where id = :id",
            nativeQuery = true)
    int markPrefilterRejected(@Param("id") long id, @Param("at") OffsetDateTime at);

    boolean existsByUrl(String url);

    boolean existsByContentHash(String contentHash);

    @Modifying
    @Query("update JobPosting p set p.lastSeenAt = :seenAt where p.url = :url")
    int markSeen(@Param("url") String url, @Param("seenAt") Instant seenAt);
}
