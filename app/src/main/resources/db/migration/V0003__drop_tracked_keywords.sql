-- Owner: ingest
-- Purpose: Naver 뉴스 수집원을 제거하면서(ADR-007) 수집 대상 키워드 테이블을 지운다. 읽는 코드가 더 이상 없다.
-- Compatibility: 게시글·출처 링크·벡터 데이터는 건드리지 않는다.
-- Rollback: V0000의 tracked_keywords 정의로 다시 만든다. 행 데이터는 복구되지 않는다.
-- Verification: 적용 후 public.tracked_keywords가 없어야 한다.
DROP TABLE tracked_keywords;
