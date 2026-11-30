-- Owner: board
-- Purpose: 조회 이벤트 소비자가 파티션마다 다음에 반영할 오프셋을 조회수와 같은 트랜잭션에 저장한다(ADR-020).
-- Tables: post_view_offsets
-- Compatibility: 새 표만 만든다. 행이 없는 파티션은 소비자가 0으로 만들어 첫 묶음을 거르지 않는다.
-- Rollback: DROP TABLE public.post_view_offsets;
-- Verification: PostViewedKafkaFaultTest (KAFKA_FAULT=true)

CREATE TABLE public.post_view_offsets (
    kafka_partition integer PRIMARY KEY,
    next_offset bigint NOT NULL
);
