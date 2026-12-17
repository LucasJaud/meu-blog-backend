ALTER TABLE tb_posts ADD COLUMN slug varchar(200);

UPDATE tb_posts
SET slug = COALESCE(
    NULLIF(trim(both '-' from regexp_replace(lower(title), '[^a-z0-9]+', '-', 'g')), ''),
    'post'
) || '-' || id;

ALTER TABLE tb_posts ALTER COLUMN slug SET NOT NULL;
CREATE UNIQUE INDEX idx_posts_slug ON tb_posts(slug);
