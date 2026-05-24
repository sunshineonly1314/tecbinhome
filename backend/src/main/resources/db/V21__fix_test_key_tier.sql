-- Fix: test-prefixed keys had tier='basic' instead of 'test'
-- This was caused by earlier code not setting tier correctly during generation
UPDATE verification_keys SET tier = 'test' WHERE key_value LIKE 'test-%' AND tier != 'test';
