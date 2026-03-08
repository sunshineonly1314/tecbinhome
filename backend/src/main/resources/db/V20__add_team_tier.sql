-- V20: 新增团队版 (team) 产品类型
-- 团队版功能与高级版 (pro) 完全一致

INSERT INTO tier_config (tier, feature_code, feature_name) VALUES
('team', 'basic_chat', '基础聊天'),
('team', 'basic_skills', '基础Skills'),
('team', 'agent-team', 'Agent Team'),
('team', 'orchestrator', 'Orchestrator'),
('team', 'memory-core', 'Memory Core'),
('team', 'advanced_skills', '高级Skills'),
('team', 'history_unlimited', '无限历史记录'),
('team', 'priority_response', '优先响应'),
('team', 'advanced_model', '高级模型');
