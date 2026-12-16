CREATE TABLE IF NOT EXISTS tb_posts_tags (
    post_id integer NOT NULL,
    tag_id  integer NOT NULL,
    CONSTRAINT pk_post_tags PRIMARY KEY (post_id, tag_id),
    CONSTRAINT fk_post_tags_post FOREIGN KEY (post_id) REFERENCES tb_posts(id) ON DELETE CASCADE,
    CONSTRAINT fk_post_tags_tag  FOREIGN KEY (tag_id)  REFERENCES tb_tags(id)
);

CREATE INDEX IF NOT EXISTS idx_posts_tags_tag_id ON tb_posts_tags(tag_id);