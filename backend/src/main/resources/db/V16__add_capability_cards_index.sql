-- 为 capability_cards 表添加 published_at 索引
-- Service 层查询使用 ORDER BY published_at DESC LIMIT 1
CREATE INDEX idx_capability_cards_published_at ON capability_cards(published_at DESC);
