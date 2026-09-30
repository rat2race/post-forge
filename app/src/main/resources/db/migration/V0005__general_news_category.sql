ALTER TABLE posts DROP CONSTRAINT posts_category_check;

ALTER TABLE posts
    ADD CONSTRAINT posts_category_check
    CHECK (category IN ('GENERAL', 'DAILY_DIGEST', 'NEWS', 'PRODUCT_LAUNCH_NEWS'));
