package com.magnoliabay.membermerge.repository;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.magnoliabay.membermerge.entity.RawSourceRecordEntity;

/** Ingest bookkeeping: the tenant lock, raw source records, review queue and rejected records. */
public interface IngestRepository extends Repository<RawSourceRecordEntity, Long> {

	/** One ingest at a time per tenant, so concurrent replays cannot race. Released at commit. */
	@Query(nativeQuery = true, value = "SELECT 1 FROM pg_advisory_xact_lock(hashtext(:tenant))")
	int lockTenant(@Param("tenant") String tenant);

	/** Returns the new row id, or empty if the same payload was already stored. */
	@Query(nativeQuery = true, value = """
			INSERT INTO raw_source_record (tenant_id, feed, member_key, payload, payload_hash, event_time)
			VALUES (:tenant, 'quillon', :memberKey, cast(:payload as jsonb), :hash, :eventTime)
			ON CONFLICT (tenant_id, feed, member_key, payload_hash) DO NOTHING RETURNING id""")
	Optional<Long> saveRaw(@Param("tenant") String tenant, @Param("memberKey") String memberKey,
			@Param("payload") String payload, @Param("hash") String hash,
			@Param("eventTime") OffsetDateTime eventTime);

	@Modifying(flushAutomatically = true)
	@Query(nativeQuery = true, value = """
			INSERT INTO review_queue (tenant_id, raw_id, member_id, reason)
			SELECT tenant_id, :rawId, id, :reason FROM member WHERE tenant_id = :tenant AND member_key = :memberKey""")
	void holdForReview(@Param("tenant") String tenant, @Param("rawId") long rawId,
			@Param("memberKey") String memberKey, @Param("reason") String reason);

	@Modifying
	@Query(nativeQuery = true, value = """
			INSERT INTO rejected_record (tenant_id, kind, reason, payload, payload_hash)
			VALUES (:tenant, :kind, :reason, cast(:payload as jsonb), :hash) ON CONFLICT DO NOTHING""")
	void saveRejected(@Param("tenant") String tenant, @Param("kind") String kind, @Param("reason") String reason,
			@Param("payload") String payload, @Param("hash") String hash);

	@Query(nativeQuery = true, value = """
			SELECT id AS "id", kind AS "kind", reason AS "reason", cast(payload AS text) AS "payload",
			       received_at AS "receivedAt"
			FROM rejected_record WHERE tenant_id = :tenant ORDER BY id DESC LIMIT :size OFFSET :offset""")
	List<RejectedRow> rejected(@Param("tenant") String tenant, @Param("size") int size, @Param("offset") long offset);

	@Query(nativeQuery = true, value = """
			SELECT q.id AS "id", m.id AS "memberId", m.member_key AS "memberKey", q.reason AS "reason",
			       cast(r.payload AS text) AS "payload", r.received_at AS "receivedAt"
			FROM review_queue q JOIN member m ON m.id = q.member_id JOIN raw_source_record r ON r.id = q.raw_id
			WHERE q.tenant_id = :tenant AND q.status = 'OPEN' ORDER BY q.id DESC LIMIT :size OFFSET :offset""")
	List<ReviewRow> heldRecords(@Param("tenant") String tenant, @Param("size") int size, @Param("offset") long offset);

	interface ReviewRow {
		long getId();

		UUID getMemberId();

		String getMemberKey();

		String getReason();

		String getPayload();

		Instant getReceivedAt();
	}

	interface RejectedRow {
		long getId();

		String getKind();

		String getReason();

		String getPayload();

		Instant getReceivedAt();
	}
}
