-- 仅用于有权开通移动作业的管理员。替换三个 NULL 后再在目标企业库中单独执行。
-- 事先在企业后台复核员工与会员实名归属，并为该员工设置部门范围和功能权限。
-- 禁止按手机后四位、昵称或会员号恰好等于员工号自动绑定。
SET @mini_tenant = NULL;
SET @mini_member = NULL;
SET @mini_staff = NULL;
SET @mini_dispatcher = 0;

SELECT m.id AS member_user_id,u.id AS staff_id,u.dept_id
FROM member_user m JOIN system_users u ON u.tenant_id=m.tenant_id
WHERE m.tenant_id=@mini_tenant AND m.id=@mini_member AND u.id=@mini_staff
  AND m.status=0 AND u.status=0 AND m.deleted=0 AND u.deleted=0;

INSERT INTO org_mini_staff(tenant_id,member_user_id,staff_id,is_enabled,is_dispatcher)
SELECT m.tenant_id,m.id,u.id,1,@mini_dispatcher
FROM member_user m JOIN system_users u ON u.tenant_id=m.tenant_id
WHERE m.tenant_id=@mini_tenant AND m.id=@mini_member AND u.id=@mini_staff
  AND m.status=0 AND u.status=0 AND m.deleted=0 AND u.deleted=0;

-- 撤销时核对三个 ID 后单独执行，保留关联记录。
-- UPDATE org_mini_staff SET is_enabled=0
-- WHERE tenant_id=@mini_tenant AND member_user_id=@mini_member AND staff_id=@mini_staff;
