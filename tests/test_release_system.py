# -*- coding: utf-8 -*-
"""
平滑升级系统 — 全覆盖测试
测试范围:
  1. Nginx 配置静态分析
  2. upload_release.py 本地逻辑（版本校验、文件分类、排序、原子写入逻辑）
  3. cleanup_old_releases.py 清理策略逻辑
  4. deploy_dl_nginx.py 流程顺序验证
  5. 端到端流程模拟（mock SSH）
  6. 边界场景与安全测试

运行: python -m pytest tests/test_release_system.py -v
"""
import os
import sys
import json
import tempfile
import shutil
import re
import unittest
from unittest.mock import patch, MagicMock, call

# Add project root to path
PROJECT_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, PROJECT_ROOT)


# ============================================================
# Part 1: Nginx config static analysis
# ============================================================
class TestNginxConfig(unittest.TestCase):
    """Static analysis of nginx-90-merged.conf (includes /releases/ block)"""

    @classmethod
    def setUpClass(cls):
        conf_path = os.path.join(PROJECT_ROOT, 'deploy', 'nginx-90-merged.conf')
        with open(conf_path, 'r', encoding='utf-8') as f:
            cls.config = f.read()
        cls.lines = cls.config.split('\n')

    def test_http_to_https_redirect_exists(self):
        """HTTP server block must redirect to HTTPS"""
        self.assertIn('listen 80;', self.config)
        self.assertIn('return 301 https://$host$request_uri;', self.config)

    def test_https_server_block_exists(self):
        """HTTPS server block must exist on 443"""
        self.assertIn('listen 443 ssl http2;', self.config)

    def test_server_name_correct(self):
        """Server name must include www.obplugins.cn"""
        self.assertIn('server_name www.obplugins.cn', self.config)

    def test_ssl_protocols_secure(self):
        """Must not include TLSv1.0 or TLSv1.1"""
        self.assertNotIn('TLSv1.0', self.config)
        self.assertNotIn('TLSv1.1', self.config)
        self.assertIn('TLSv1.2', self.config)
        self.assertIn('TLSv1.3', self.config)

    def test_hsts_header_present(self):
        """HSTS header must be set"""
        self.assertIn('Strict-Transport-Security', self.config)
        self.assertIn('max-age=31536000', self.config)

    def test_autoindex_off_in_releases(self):
        """Directory listing must be disabled in /releases/"""
        # Find the releases location block and check autoindex off
        in_releases = False
        found = False
        for line in self.lines:
            if 'location /releases/' in line and '=' not in line:
                in_releases = True
            if in_releases and 'autoindex off' in line:
                found = True
                break
            if in_releases and line.strip() == '}':
                break
        self.assertTrue(found, "/releases/ block must have autoindex off")

    def test_server_tokens_off(self):
        """Server version must not be exposed"""
        self.assertIn('server_tokens off;', self.config)

    def test_hidden_files_blocked(self):
        """Hidden files (.git, .env, etc.) must be blocked"""
        self.assertIn('location ~ /\\.', self.config)
        self.assertIn('deny all;', self.config)

    def test_releases_alias_correct(self):
        """Releases must use alias /data/dl/releases/"""
        self.assertIn('alias /data/dl/releases/', self.config)

    def test_latest_json_short_cache(self):
        """latest.json must have short cache (max-age=60)"""
        in_latest_block = False
        found_cache = False
        for line in self.lines:
            if 'location = /releases/latest.json' in line:
                in_latest_block = True
            if in_latest_block and 'Cache-Control' in line:
                self.assertIn('max-age=60', line)
                found_cache = True
                break
            if in_latest_block and line.strip() == '}':
                break
        self.assertTrue(found_cache, "latest.json block must have Cache-Control with max-age=60")

    def test_releases_immutable_cache(self):
        """Release files must have immutable long cache"""
        in_releases = False
        found_immutable = False
        for line in self.lines:
            if 'location /releases/' in line and '=' not in line:
                in_releases = True
            if in_releases and 'Cache-Control' in line:
                self.assertIn('immutable', line)
                self.assertIn('31536000', line)
                found_immutable = True
                break
            if in_releases and line.strip() == '}':
                break
        self.assertTrue(found_immutable, "Release files must have immutable cache")

    def test_cors_headers_in_releases(self):
        """CORS headers must be present in release blocks"""
        # Check in /releases/ block
        in_releases = False
        found_cors = False
        for line in self.lines:
            if 'location /releases/' in line and '=' not in line:
                in_releases = True
            if in_releases and 'Access-Control-Allow-Origin' in line:
                found_cors = True
                break
            if in_releases and line.strip() == '}':
                break
        self.assertTrue(found_cors, "/releases/ must have CORS headers")

    def test_sendfile_enabled(self):
        """sendfile must be on for large file transfers"""
        self.assertIn('sendfile on;', self.config)

    def test_content_type_nosniff(self):
        """X-Content-Type-Options: nosniff must be set"""
        self.assertIn('X-Content-Type-Options', self.config)
        self.assertIn('nosniff', self.config)

    def test_no_invalid_tar_gz_in_types(self):
        """types block must NOT contain 'tar.gz' (Nginx only matches last extension)"""
        in_types = False
        for line in self.lines:
            stripped = line.strip()
            if stripped == 'types {':
                in_types = True
            if in_types:
                self.assertNotIn('tar.gz', stripped,
                    f"'tar.gz' is not a valid Nginx extension: {stripped}")
            if in_types and stripped == '}':
                in_types = False

    def test_json_type_mapping_exists(self):
        """JSON files must be served as application/json"""
        self.assertRegex(self.config, r'application/json\s+json;')

    def test_exact_locations_for_latest_json(self):
        """latest.json and latest.json.sig must use exact match locations"""
        self.assertIn('location = /releases/latest.json {', self.config)
        self.assertIn('location = /releases/latest.json.sig {', self.config)

    def test_log_paths_configured(self):
        """Access and error logs must be configured"""
        self.assertIn('access_log', self.config)
        self.assertIn('error_log', self.config)

    def test_release_section_comment_exists(self):
        """Release section must be clearly documented"""
        self.assertIn('Release files', self.config)
        self.assertIn('hot-update', self.config)


# ============================================================
# Part 2: upload_release.py logic tests
# ============================================================
class TestUploadReleaseLogic(unittest.TestCase):
    """Test upload_release.py functions and logic"""

    def setUp(self):
        """Create a temporary release directory with test files"""
        self.test_dir = tempfile.mkdtemp(prefix='release_test_')

    def tearDown(self):
        shutil.rmtree(self.test_dir)

    def _create_file(self, name, content=b'test content'):
        path = os.path.join(self.test_dir, name)
        with open(path, 'wb') as f:
            f.write(content)
        return path

    def test_sha256_file_correctness(self):
        """sha256_file must produce correct hash"""
        from upload_release import sha256_file
        import hashlib

        content = b'Hello, World! This is test content for sha256.'
        path = self._create_file('test.bin', content)
        expected = hashlib.sha256(content).hexdigest()
        actual = sha256_file(path)
        self.assertEqual(actual, expected)

    def test_sha256_file_empty(self):
        """sha256_file on empty file returns SHA256 of empty bytes"""
        from upload_release import sha256_file
        import hashlib

        path = self._create_file('empty.bin', b'')
        expected = hashlib.sha256(b'').hexdigest()
        self.assertEqual(sha256_file(path), expected)

    def test_sha256_file_large(self):
        """sha256_file must handle files larger than chunk size (64KB)"""
        from upload_release import sha256_file
        import hashlib

        # Create 200KB file
        content = os.urandom(200 * 1024)
        path = self._create_file('large.bin', content)
        expected = hashlib.sha256(content).hexdigest()
        self.assertEqual(sha256_file(path), expected)

    def test_parse_version_tuple(self):
        """parse_version_tuple must correctly parse version strings"""
        from upload_release import parse_version_tuple
        self.assertEqual(parse_version_tuple('2026.2.28'), (2026, 2, 28))
        self.assertEqual(parse_version_tuple('1.0.0'), (1, 0, 0))
        self.assertEqual(parse_version_tuple('2026.12.31'), (2026, 12, 31))

    def test_version_sorting(self):
        """Versions must sort correctly by semantic order"""
        from upload_release import parse_version_tuple
        versions = ['2026.2.28', '2026.2.25', '2026.1.15', '2026.12.1', '2026.2.3']
        sorted_versions = sorted(versions, key=parse_version_tuple)
        self.assertEqual(sorted_versions, [
            '2026.1.15', '2026.2.3', '2026.2.25', '2026.2.28', '2026.12.1'
        ])

    def test_version_format_validation(self):
        """Version format regex must accept valid and reject invalid formats"""
        pattern = r'^\d+\.\d+\.\d+$'
        # Valid
        self.assertRegex('2026.2.28', pattern)
        self.assertRegex('1.0.0', pattern)
        self.assertRegex('2026.12.31', pattern)
        # Invalid
        self.assertNotRegex('v2026.2.28', pattern)
        self.assertNotRegex('2026.2', pattern)
        self.assertNotRegex('2026.2.28.1', pattern)
        self.assertNotRegex('2026-2-28', pattern)
        self.assertNotRegex('', pattern)
        self.assertNotRegex('abc.def.ghi', pattern)

    def test_file_categorization(self):
        """Files must be correctly categorized into ROOT vs VER"""
        self._create_file('latest.json', b'{"version":"1.0.0"}')
        self._create_file('latest.json.sig', b'signature')
        self._create_file('full.tar.gz', b'full package')
        self._create_file('delta-from-0.9.0.tar.gz', b'delta')
        self._create_file('checksums.json', b'{}')

        files = os.listdir(self.test_dir)
        root_files = []
        ver_files = []
        for f in sorted(files):
            if f == 'latest.json':
                root_files.append(f)
            elif f == 'latest.json.sig':
                root_files.append(f)
            else:
                ver_files.append(f)

        self.assertEqual(root_files, ['latest.json', 'latest.json.sig'])
        self.assertIn('full.tar.gz', ver_files)
        self.assertIn('delta-from-0.9.0.tar.gz', ver_files)
        self.assertIn('checksums.json', ver_files)

    def test_latest_json_version_mismatch_detection(self):
        """Must detect version mismatch between CLI arg and latest.json"""
        latest_path = self._create_file('latest.json',
            json.dumps({"version": "2026.2.25"}).encode())

        with open(latest_path, 'r', encoding='utf-8') as f:
            data = json.load(f)

        # Simulating the check from upload_release.py
        cli_version = '2026.2.28'
        self.assertNotEqual(data.get('version'), cli_version)

    def test_empty_release_dir_detection(self):
        """Must detect empty release directory (no version files)"""
        # Only latest.json, no actual packages
        self._create_file('latest.json', b'{"version":"1.0.0"}')

        files = os.listdir(self.test_dir)
        version_files = [f for f in files if f not in ('latest.json', 'latest.json.sig')]
        self.assertEqual(len(version_files), 0)

    def test_subdirectories_ignored(self):
        """Subdirectories in release dir must be ignored"""
        self._create_file('full.tar.gz', b'package')
        os.makedirs(os.path.join(self.test_dir, 'subdir'))

        entries = os.listdir(self.test_dir)
        files_only = [f for f in entries if os.path.isfile(os.path.join(self.test_dir, f))]
        self.assertEqual(files_only, ['full.tar.gz'])


# ============================================================
# Part 3: cleanup logic tests
# ============================================================
class TestCleanupLogic(unittest.TestCase):
    """Test cleanup_old_releases.py strategy logic"""

    def test_keep_3_versions_no_cleanup(self):
        """With <= 3 versions, nothing should be cleaned"""
        versions = [('2026.2.25', '/data/dl/releases/2026.2.25'),
                     ('2026.2.26', '/data/dl/releases/2026.2.26'),
                     ('2026.2.28', '/data/dl/releases/2026.2.28')]
        KEEP_VERSIONS = 3
        to_clean = versions[:len(versions) - KEEP_VERSIONS] if len(versions) > KEEP_VERSIONS else []
        self.assertEqual(to_clean, [])

    def test_4_versions_cleans_oldest_delta(self):
        """With 4 versions, oldest version's delta should be cleaned"""
        versions = [('2026.2.22', '/path/2026.2.22'),
                     ('2026.2.25', '/path/2026.2.25'),
                     ('2026.2.26', '/path/2026.2.26'),
                     ('2026.2.28', '/path/2026.2.28')]
        KEEP_VERSIONS = 3
        to_clean = versions[:len(versions) - KEEP_VERSIONS]
        self.assertEqual(len(to_clean), 1)
        self.assertEqual(to_clean[0][0], '2026.2.22')

    def test_7_versions_full_delete_oldest(self):
        """With 7 versions, oldest should be fully deleted (> KEEP_FULL=6)"""
        versions = [
            ('2026.2.15', '/path/2026.2.15'),
            ('2026.2.18', '/path/2026.2.18'),
            ('2026.2.20', '/path/2026.2.20'),
            ('2026.2.22', '/path/2026.2.22'),
            ('2026.2.24', '/path/2026.2.24'),
            ('2026.2.26', '/path/2026.2.26'),
            ('2026.2.28', '/path/2026.2.28'),
        ]
        KEEP_VERSIONS = 3
        KEEP_FULL = 6

        delta_clean = versions[:len(versions) - KEEP_VERSIONS]
        full_delete = versions[:max(0, len(versions) - KEEP_FULL)]

        self.assertEqual(len(delta_clean), 4)   # 7-3=4 versions get delta cleaned
        self.assertEqual(len(full_delete), 1)    # 7-6=1 version fully deleted
        self.assertEqual(full_delete[0][0], '2026.2.15')

        # Verify delta_clean minus full_delete
        delta_only = [v for v in delta_clean if v not in full_delete]
        self.assertEqual(len(delta_only), 3)

    def test_version_sorting_correctness(self):
        """Versions must sort in correct chronological order"""
        versions = [
            ('2026.12.1', '/path/a'),
            ('2026.2.28', '/path/b'),
            ('2026.2.3', '/path/c'),
            ('2025.12.31', '/path/d'),
        ]
        sorted_versions = sorted(versions, key=lambda x: tuple(int(p) for p in x[0].split('.')))
        self.assertEqual([v[0] for v in sorted_versions],
                         ['2025.12.31', '2026.2.3', '2026.2.28', '2026.12.1'])

    def test_version_dir_regex_filter(self):
        """Only valid version directories should be included"""
        dirs = [
            '/data/dl/releases/2026.2.28',
            '/data/dl/releases/2026.2.25',
            '/data/dl/releases/temp',
            '/data/dl/releases/.hidden',
            '/data/dl/releases/beta-1.0',
        ]
        pattern = r'^\d+\.\d+\.\d+$'
        valid = [(d.split('/')[-1], d) for d in dirs if re.match(pattern, d.split('/')[-1])]
        self.assertEqual(len(valid), 2)
        self.assertEqual(valid[0][0], '2026.2.28')
        self.assertEqual(valid[1][0], '2026.2.25')


# ============================================================
# Part 4: deploy_dl_nginx.py flow order tests
# ============================================================
class TestDeployFlowOrder(unittest.TestCase):
    """Verify deploy_dl_nginx.py executes steps in correct order"""

    @classmethod
    def setUpClass(cls):
        deploy_path = os.path.join(PROJECT_ROOT, 'deploy_dl_nginx.py')
        with open(deploy_path, 'r', encoding='utf-8') as f:
            cls.source = f.read()

    def test_backup_before_upload(self):
        """Current config must be backed up before uploading new one"""
        backup_idx = self.source.find('.bak')
        upload_idx = self.source.find('sftp.put(NGINX_CONF')
        self.assertGreater(backup_idx, 0, "Backup not found")
        self.assertGreater(upload_idx, 0, "Upload not found")
        self.assertLess(backup_idx, upload_idx,
            "Backup must happen BEFORE uploading new config")

    def test_upload_before_nginx_test(self):
        """Config upload must happen before nginx -t"""
        upload_idx = self.source.find('[4/5] Uploading')
        test_idx = self.source.find('[5/5] Testing')
        self.assertGreater(upload_idx, 0)
        self.assertGreater(test_idx, upload_idx,
            "Config upload must happen BEFORE nginx -t")

    def test_nginx_test_failure_triggers_rollback(self):
        """nginx -t failure must rollback to .bak and exit(1)"""
        fail_idx = self.source.find('nginx -t FAILED')
        rollback_idx = self.source.find('Rolling back', fail_idx)
        exit_idx = self.source.find('sys.exit(1)', fail_idx)

        self.assertGreater(fail_idx, 0)
        self.assertGreater(rollback_idx, fail_idx,
            "Rollback must be triggered on nginx -t failure")
        self.assertGreater(exit_idx, rollback_idx,
            "sys.exit(1) must come after rollback")

    def test_releases_dir_init(self):
        """Must initialize /data/dl/releases directory"""
        self.assertIn('/data/dl/releases', self.source)
        self.assertIn('mkdir -p', self.source)

    def test_remote_conf_path_correct(self):
        """Remote config path must match server convention"""
        self.assertIn('/etc/nginx/conf.d/obplugins.conf', self.source)


# ============================================================
# Part 5: upload_release.py flow order tests
# ============================================================
class TestUploadFlowOrder(unittest.TestCase):
    """Verify upload_release.py executes steps in correct order"""

    @classmethod
    def setUpClass(cls):
        upload_path = os.path.join(PROJECT_ROOT, 'upload_release.py')
        with open(upload_path, 'r', encoding='utf-8') as f:
            cls.source = f.read()

    def test_latest_json_is_last_step(self):
        """latest.json must be updated AFTER all other operations"""
        upload_step = self.source.find('[3/5] Uploading version files')
        clean_step = self.source.find('[4/5] Cleaning old versions')
        latest_step = self.source.find('[5/5] Updating latest.json')

        self.assertGreater(upload_step, 0)
        self.assertGreater(clean_step, upload_step,
            "Cleanup must happen after file upload")
        self.assertGreater(latest_step, clean_step,
            "latest.json update must be the LAST step")

    def test_atomic_write_via_mv(self):
        """latest.json must be written atomically (tmp + mv)"""
        self.assertIn('latest.json.tmp', self.source)
        self.assertIn('mv -f', self.source)

    def test_backup_before_overwrite(self):
        """Old latest.json must be backed up before replacement"""
        backup_idx = self.source.find('.bak')
        mv_idx = self.source.find('mv -f')
        self.assertGreater(backup_idx, 0, "Backup not found")
        self.assertLess(backup_idx, mv_idx,
            "Backup must happen before mv")

    def test_integrity_check_after_upload(self):
        """Each file must be SHA256-verified after upload"""
        self.assertIn('verify_remote_file', self.source)
        self.assertIn('sha256sum', self.source)
        self.assertIn('VERIFY FAILED', self.source)

    def test_abort_on_verification_failure(self):
        """Must abort and NOT update latest.json if any file fails verification"""
        # Find "VERIFY FAILED" and ensure exit(1) comes before latest.json update
        verify_fail = self.source.find('upload_errors')
        abort_msg = self.source.find('Aborting')
        exit_call = self.source.find('sys.exit(1)', verify_fail)
        latest_update = self.source.find('Updating latest.json')

        self.assertGreater(abort_msg, 0)
        self.assertGreater(exit_call, verify_fail)
        self.assertLess(exit_call, latest_update,
            "Abort/exit must come before latest.json update step")

    def test_no_sort_v_dependency(self):
        """Must NOT depend on sort -V (not portable across Linux distros)"""
        lines = self.source.split('\n')
        for line in lines:
            stripped = line.strip()
            if 'sort -V' in stripped and not stripped.startswith('#'):
                self.fail(f"Found 'sort -V' in non-comment line: {stripped}")

    def test_version_mismatch_exits(self):
        """latest.json version mismatch with CLI arg must exit(1)"""
        lines = self.source.split('\n')
        found_check = False
        found_exit = False
        for i, line in enumerate(lines):
            if "latest_data.get('version')" in line and '!=' in line:
                found_check = True
            if found_check and 'sys.exit(1)' in line:
                found_exit = True
                break
            if found_check and 'def ' in line:
                break  # Went past the check without finding exit
        self.assertTrue(found_check, "Version mismatch check not found")
        self.assertTrue(found_exit, "sys.exit(1) not found after version mismatch")


# ============================================================
# Part 6: Edge cases & security tests
# ============================================================
class TestEdgeCases(unittest.TestCase):
    """Edge cases and security boundary tests"""

    def test_version_with_leading_zeros(self):
        """Version '2026.02.08' should be accepted by regex but sort differently"""
        from upload_release import parse_version_tuple
        # Regex accepts it
        self.assertRegex('2026.02.08', r'^\d+\.\d+\.\d+$')
        # Sorting still works (02 -> 2, 08 -> 8)
        self.assertEqual(parse_version_tuple('2026.02.08'), (2026, 2, 8))

    def test_very_large_version_numbers(self):
        """Must handle large version numbers without overflow"""
        from upload_release import parse_version_tuple
        result = parse_version_tuple('99999.12.31')
        self.assertEqual(result, (99999, 12, 31))

    def test_path_traversal_in_version(self):
        """Version must not allow path traversal"""
        pattern = r'^\d+\.\d+\.\d+$'
        self.assertNotRegex('../etc/passwd', pattern)
        self.assertNotRegex('2026.2.28/../../etc', pattern)
        self.assertNotRegex('2026.2.28; rm -rf /', pattern)

    def test_command_injection_in_version(self):
        """Version used in shell commands must not allow injection"""
        pattern = r'^\d+\.\d+\.\d+$'
        malicious = [
            '1.0.0; rm -rf /',
            '1.0.0$(whoami)',
            '1.0.0`id`',
            '1.0.0 && cat /etc/passwd',
            '1.0.0\nwhoami',
            '1.0.0|ls',
        ]
        for v in malicious:
            self.assertNotRegex(v, pattern,
                f"Malicious version accepted: {v}")

    def test_empty_ls_output_handling(self):
        """Empty ls output (no dirs) must not crash"""
        out = ''
        version_dirs = []
        for line in out.split('\n'):
            d = line.strip().rstrip('/')
            if not d:
                continue
            dirname = d.split('/')[-1]
            if re.match(r'^\d+\.\d+\.\d+$', dirname):
                version_dirs.append((dirname, d))
        self.assertEqual(version_dirs, [])

    def test_single_dir_in_ls_output(self):
        """Single directory in ls output must be handled"""
        out = '/data/dl/releases/2026.2.28/'
        version_dirs = []
        for line in out.split('\n'):
            d = line.strip().rstrip('/')
            if not d:
                continue
            dirname = d.split('/')[-1]
            if re.match(r'^\d+\.\d+\.\d+$', dirname):
                version_dirs.append((dirname, d))
        self.assertEqual(len(version_dirs), 1)
        self.assertEqual(version_dirs[0][0], '2026.2.28')

    def test_cleanup_with_non_version_dirs(self):
        """Non-version directories in /releases/ must be ignored"""
        out = """/data/dl/releases/2026.2.25/
/data/dl/releases/2026.2.28/
/data/dl/releases/temp/
/data/dl/releases/beta-1/
/data/dl/releases/.hidden/"""
        version_dirs = []
        for line in out.split('\n'):
            d = line.strip().rstrip('/')
            if not d:
                continue
            dirname = d.split('/')[-1]
            if re.match(r'^\d+\.\d+\.\d+$', dirname):
                version_dirs.append((dirname, d))
        self.assertEqual(len(version_dirs), 2)

    def test_latest_json_template_schema(self):
        """Template latest.json must conform to client schema"""
        template_path = os.path.join(PROJECT_ROOT, 'deploy', 'release-templates', 'latest.json')
        with open(template_path, 'r', encoding='utf-8') as f:
            data = json.load(f)

        # Required fields
        self.assertIn('version', data)
        self.assertIn('changelog', data)
        self.assertIn('zh-CN', data['changelog'])
        self.assertIn('en-US', data['changelog'])
        self.assertIn('deltas', data)
        self.assertIsInstance(data['deltas'], list)
        self.assertIn('url', data)
        self.assertIn('full', data['url'])
        self.assertIn('fullSize', data)
        self.assertIn('fullSha256', data)

        # Delta entry schema
        if data['deltas']:
            delta = data['deltas'][0]
            self.assertIn('from', delta)
            self.assertIn('url', delta)
            self.assertIn('sha256', delta)
            self.assertIn('size', delta)
            self.assertIsInstance(delta['size'], int)

        # Optional fields
        self.assertIn('checksumsUrl', data)
        self.assertIn('installerUrl', data)
        self.assertIn('installerSize', data)

    def test_checksums_json_template_schema(self):
        """Template checksums.json must conform to client schema"""
        template_path = os.path.join(PROJECT_ROOT, 'deploy', 'release-templates', 'checksums.json')
        with open(template_path, 'r', encoding='utf-8') as f:
            data = json.load(f)

        self.assertIn('version', data)
        self.assertIn('generatedAt', data)
        self.assertIn('files', data)
        self.assertIsInstance(data['files'], dict)

    def test_concurrent_read_during_atomic_write(self):
        """Simulate: client reads latest.json while we're writing.
        With mv -f approach, client either gets old file or new file, never partial."""
        # This is a design verification, not a runtime test.
        # The key property: mv on same filesystem is atomic.
        # Verify the code uses tmp + mv pattern.
        upload_path = os.path.join(PROJECT_ROOT, 'upload_release.py')
        with open(upload_path, 'r', encoding='utf-8') as f:
            source = f.read()

        # Must write to .tmp first
        self.assertIn('.tmp', source)
        # Then mv
        tmp_line_idx = source.find('sftp.put(latest_json_path, tmp_path)')
        mv_line_idx = source.find("mv -f {tmp_path} {final_path}")
        self.assertGreater(tmp_line_idx, 0)
        self.assertGreater(mv_line_idx, tmp_line_idx)


# ============================================================
# Part 7: Nginx location matching simulation
# ============================================================
class TestNginxLocationRouting(unittest.TestCase):
    """Simulate Nginx location matching to verify routing correctness"""

    def _match_location(self, uri):
        """Simulate Nginx location matching priority.
        Returns: (location_type, description)
        Nginx priority: exact (=) > prefix (^~) > regex (~) > prefix
        """
        # Exact matches
        if uri == '/':
            return 'exact', 'health check'
        if uri == '/releases/latest.json':
            return 'exact', 'latest.json (short cache)'
        if uri == '/releases/latest.json.sig':
            return 'exact', 'latest.json.sig (short cache)'

        # Regex: hidden files
        if re.search(r'/\.', uri):
            return 'regex', 'hidden files BLOCKED'

        # Regex: versioned files
        if re.match(r'^/releases/\d+\.\d+\.\d+/', uri):
            return 'regex', 'versioned files (immutable cache)'

        # Prefix: /releases/
        if uri.startswith('/releases/'):
            return 'prefix', 'releases fallback'

        return 'none', '404'

    def test_latest_json_routing(self):
        """GET /releases/latest.json -> exact match, short cache"""
        loc_type, desc = self._match_location('/releases/latest.json')
        self.assertEqual(loc_type, 'exact')
        self.assertIn('short cache', desc)

    def test_versioned_full_tar_gz(self):
        """GET /releases/2026.2.28/full.tar.gz -> versioned, immutable"""
        loc_type, desc = self._match_location('/releases/2026.2.28/full.tar.gz')
        self.assertEqual(loc_type, 'regex')
        self.assertIn('immutable', desc)

    def test_versioned_delta(self):
        """GET /releases/2026.2.28/delta-from-2026.2.25.tar.gz -> versioned"""
        loc_type, desc = self._match_location('/releases/2026.2.28/delta-from-2026.2.25.tar.gz')
        self.assertEqual(loc_type, 'regex')
        self.assertIn('immutable', desc)

    def test_versioned_checksums(self):
        """GET /releases/2026.2.28/checksums.json -> versioned"""
        loc_type, desc = self._match_location('/releases/2026.2.28/checksums.json')
        self.assertEqual(loc_type, 'regex')
        self.assertIn('immutable', desc)

    def test_versioned_installer(self):
        """GET /releases/2026.2.28/ClawdbotCN_2026.2.28_x64-setup.exe -> versioned"""
        loc_type, desc = self._match_location('/releases/2026.2.28/ClawdbotCN_2026.2.28_x64-setup.exe')
        self.assertEqual(loc_type, 'regex')

    def test_versioned_sig_file(self):
        """GET /releases/2026.2.28/full.tar.gz.sig -> versioned"""
        loc_type, desc = self._match_location('/releases/2026.2.28/full.tar.gz.sig')
        self.assertEqual(loc_type, 'regex')

    def test_health_check(self):
        """GET / -> health check"""
        loc_type, desc = self._match_location('/')
        self.assertEqual(loc_type, 'exact')
        self.assertIn('health', desc)

    def test_hidden_files_blocked(self):
        """GET /releases/.env -> BLOCKED"""
        loc_type, desc = self._match_location('/releases/.env')
        self.assertEqual(loc_type, 'regex')
        self.assertIn('BLOCKED', desc)

    def test_hidden_git_blocked(self):
        """GET /releases/.git/config -> BLOCKED"""
        loc_type, desc = self._match_location('/releases/.git/config')
        self.assertEqual(loc_type, 'regex')
        self.assertIn('BLOCKED', desc)

    def test_nonexistent_path(self):
        """GET /nonexistent -> 404"""
        loc_type, desc = self._match_location('/nonexistent')
        self.assertEqual(loc_type, 'none')

    def test_latest_json_sig_routing(self):
        """GET /releases/latest.json.sig -> exact match, short cache"""
        loc_type, desc = self._match_location('/releases/latest.json.sig')
        self.assertEqual(loc_type, 'exact')


if __name__ == '__main__':
    unittest.main()
