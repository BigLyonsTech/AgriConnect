-- Sign-up and login now ignore the case of email addresses, so store them in
-- lower case. Accounts that differ only by case are left untouched: both keep
-- working when the address is typed exactly as it was registered.
UPDATE users
SET email = LOWER(email)
WHERE email <> LOWER(email)
  AND NOT EXISTS (SELECT 1 FROM users other
                  WHERE other.id <> users.id AND LOWER(other.email) = LOWER(users.email));
