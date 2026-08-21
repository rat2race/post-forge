-- Owner: app
-- Purpose: ADR-004 스코프 컷. catalog/price/messaging 및 상품 수집·구매 투표 축의 테이블을 제거한다.
-- Tables: post_reference_links, outbox_events, price_snapshots, offers, raw_products, product_embeddings,
--         product_match_candidates, product_categories, products, post_product_links,
--         collection_jobs, post_purchase_vote, tracked_keywords
-- Compatibility: 해당 축의 코드가 모두 삭제된 뒤에만 적용한다. 보존할 실데이터가 없다는 전제.
-- Rollback: V0000 baseline의 대응 DDL을 다시 적용해야 하며, 데이터는 복구되지 않는다.
-- Verification: Flyway 적용 후 Hibernate ddl-auto=validate 통과.

DROP TABLE IF EXISTS public.outbox_events CASCADE;
DROP TABLE IF EXISTS public.price_snapshots CASCADE;
DROP TABLE IF EXISTS public.offers CASCADE;
DROP TABLE IF EXISTS public.raw_products CASCADE;
DROP TABLE IF EXISTS public.product_embeddings CASCADE;
DROP TABLE IF EXISTS public.product_match_candidates CASCADE;
DROP TABLE IF EXISTS public.post_product_links CASCADE;
DROP TABLE IF EXISTS public.products CASCADE;
DROP TABLE IF EXISTS public.product_categories CASCADE;
DROP TABLE IF EXISTS public.collection_jobs CASCADE;
DROP TABLE IF EXISTS public.post_purchase_vote CASCADE;

-- tracked_keywords는 ingest/news로 이동하며 상품 소스 축(source)을 잃는다.
DELETE FROM public.tracked_keywords a
    USING public.tracked_keywords b
WHERE a.keyword = b.keyword
  AND a.id > b.id;

ALTER TABLE public.tracked_keywords
    DROP CONSTRAINT IF EXISTS uk_tracked_keywords_source_keyword,
    DROP CONSTRAINT IF EXISTS tracked_keywords_source_check,
    DROP COLUMN IF EXISTS source;

ALTER TABLE public.tracked_keywords
    ADD CONSTRAINT uk_tracked_keywords_keyword UNIQUE (keyword);

-- post_reference_links.product_id는 catalog 상품을 가리키던 축이라 함께 제거한다.
DROP INDEX IF EXISTS idx_post_reference_links_product_id;

ALTER TABLE public.post_reference_links
    DROP COLUMN IF EXISTS product_id;
