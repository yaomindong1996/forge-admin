CREATE TABLE dataset_orders (
    id BIGINT PRIMARY KEY, tenant_id BIGINT NOT NULL, department_id BIGINT NOT NULL, owner_id BIGINT NOT NULL,
    region_code VARCHAR(12) NOT NULL, kind VARCHAR(12) NOT NULL, title VARCHAR(80) NOT NULL
);

INSERT INTO dataset_orders (id, tenant_id, department_id, owner_id, region_code, kind, title)
VALUES (1, 1, 74, 24, '150000', 'primary', 'OWN-ROOT'),
       (2, 1, 73, 22, '150101', 'secondary', 'ORG-DESCENDANT'),
       (3, 2, 73, 24, '150101', 'primary', 'OTHER-TENANT'),
       (4, 1, 74, 24, '110000', 'primary', 'OTHER-REGION'),
       (5, 1, 74, 22, '150101', 'secondary', 'UNRELATED'),
       (6, 1, 73, 22, '150100', 'secondary', 'ORG-CHILD');
