-- Built-in demo engineer and sample repository binding.
-- Password is `demo123`; only the bcrypt hash is stored.

INSERT INTO engineer_account (id, username, password_hash, display_name, status)
VALUES (
    '11111111-1111-1111-1111-111111111111',
    'demo',
    crypt('demo123', gen_salt('bf', 10)),
    '演示工程师',
    'ACTIVE'
);

INSERT INTO repository_binding (
    id, name, source_type, local_path, default_branch, remote_url
) VALUES (
    '22222222-2222-2222-2222-222222222222',
    '示例事项列表',
    'SAMPLE',
    'samples/item-list',
    'main',
    NULL
);
