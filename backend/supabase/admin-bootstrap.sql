-- Run only in the Supabase SQL Editor after creating the intended admin user
-- in Authentication > Users. Replace the email before executing.
-- This grants owner-level admin access to exactly one matching Auth user.

insert into public.admin_users (user_id, role)
select id, 'owner'
from auth.users
where lower(email) = lower('replace-with-your-admin-email@example.com')
on conflict (user_id) do update set role = excluded.role;

-- Confirm exactly which user was allow-listed:
select a.user_id, u.email, a.role, a.created_at
from public.admin_users a
join auth.users u on u.id = a.user_id;
