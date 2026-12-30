# Per Day (version 0.4)

## Get the APK (free)
1. Create a new repository on github.com.
2. Upload everything inside this folder, including the hidden `.github` folder.
   With git: `git init`, `git add .`, `git commit -m "Per Day 0.2"`, then push to your repository.
3. Open the **Actions** tab and wait for **Build APK**.
4. Open the finished run, download **PerDay-apk**, unzip it and install the APK on your phone.

If the build fails, copy the red error lines and send them to Claude.

## Add the widget
Long-press the home screen, choose Widgets, then Per Day.

## Turn on accounts and admin (Supabase, free)
The app works as a guest app without this.

1. Create a project at supabase.com.
2. SQL Editor: paste all of `supabase/schema.sql` and click Run.
3. Authentication settings: turn **Confirm email** off. Supabase's built-in email sender is very
   limited. Admin approval still protects the app, but email addresses are not verified.
4. Copy the **Project URL** and the **publishable** (anon) key into
   `app/src/main/res/values/cloud.xml`. Never use the secret or service_role key.
5. Upload the change to GitHub, build, install, then in Settings tap **Request an account**.
6. Make yourself admin. In SQL Editor run, with your email:

       update public.profiles set is_admin = true, status = 'approved'
       where email = 'you@example.com';

7. In the app tap Sign in. The Admin dashboard button appears.

## Email sign-in links
1. Supabase > Authentication > URL Configuration: add `perday://login` to **Redirect URLs**.
2. Supabase's built-in email only reaches your own team's addresses, about 2 per hour.
   For other users, set up **custom SMTP** in Authentication settings with an email provider.
3. Open the link on the same phone that asked for it. If an email app's own browser does nothing,
   open the link in the phone's main browser.

Password sign-in still works without any of this.

## Written but not yet compiled or run on a phone
Learning screens, own items, history, widget, reminders, account request and sign in,
sync, admin dashboard.

## Not done
- Full content: only 27 sample items, not 1,500
- Pronunciation and extra notes fields, grammar practice questions, step-by-step math layout
- Theme choice, password reset, account deletion
- Managing topics as their own list, admin user-activity reports
- Grammar and math repeat automatically; the admin cannot configure it
- Own items are stored with other user data, not in separate server tables
- Two phones syncing at the same moment can overwrite one another; sync again on both
- Widget content is not yet hidden or adjusted for very small sizes

## Test the learning rules
    mkdir -p /tmp/pd && javac -d /tmp/pd app/src/main/java/com/perday/app/Core.java app/src/main/java/com/perday/app/Sync.java tests/CoreTest.java
    java -cp /tmp/pd CoreTest app/src/main/assets/content.txt

## Known limits
- After midnight the widget can take a few minutes, or up to about 30, to show the new day.
- Reminders are inexact and can arrive some minutes late.

`tests/security_test.sql` checks the database rules on a local PostgreSQL (not on real Supabase).

Illustrations and icons come from `tools/art.py` (original artwork). The Poppins font is licensed under the SIL Open Font License.
