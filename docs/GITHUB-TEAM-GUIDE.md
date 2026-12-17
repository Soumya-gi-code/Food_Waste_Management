# Putting AnnaDaan on GitHub - with all 5 members as real contributors

GitHub's "Contributors" graph lists every person who has **commits** in the repository, matched by the **e-mail address
in the commit**. So the honest way to show 5 contributors is: every member makes real commits from their own account.

## 0. One-time setup for EVERY member (on their own laptop)

```
git config --global user.name "Your Real Name"
git config --global user.email "the-email-of-your-GitHub-account@example.com"
```
The e-mail must be one of the verified e-mails of your GitHub account (GitHub > Settings > Emails), or your
`ID+username@users.noreply.github.com` address. Otherwise the commit is NOT linked to your profile.

## 1. Team leader (once)

1. Unzip the project into a NEW folder (not inside another git project), e.g. `C:\Users\you\Desktop\AnnaDaan`.
2. On github.com click **New repository** -> name `annadaan-food-donation` -> Public -> do NOT tick README / .gitignore -> Create.
3. In the project folder:
   ```
   git init
   git add .
   git commit -m "Initial commit: AnnaDaan Spring Boot project"
   git branch -M main
   git remote add origin https://github.com/<leader-username>/annadaan-food-donation.git
   git push -u origin main
   ```
4. Repository > **Settings > Collaborators > Add people** -> add the other 4 members by GitHub username. They accept the e-mail invite.
5. Repository > **Settings > Branches > Add rule** for `main` (optional): require a pull request before merging.

## 2. Every other member

```
git clone https://github.com/<leader-username>/annadaan-food-donation.git
cd annadaan-food-donation
git checkout -b feature/<your-name>-<your-part>
```
Do your real work (see section 4), then:
```
git add .
git commit -m "docs: add database screenshots and notes"
git push -u origin feature/<your-name>-<your-part>
```
On GitHub press **Compare & pull request** -> Create pull request -> the leader reviews and presses **Merge**.
After merging, everybody runs `git checkout main` and `git pull`.

Tips: commit small and often (3-5 commits each looks and is better than one giant commit), write clear messages,
never push your real MySQL password (use the `DB_PASSWORD` environment variable).

## 3. How to check it worked

Repository > **Insights > Contributors** (can take a few minutes) or `git shortlog -sne` in the project folder
must show 5 different names.

## 4. A real task for each member (matches the split in docs/EXPLAIN.md)

| Member | Area | Suggested commits (real work, ~30-60 min) |
|---|---|---|
| 1 | Database | Run `database/schema.sql` on MySQL, run `database/demo-queries.sql`, add screenshots to `docs/screenshots/`, add an "ER diagram" image to the README |
| 2 | Services / business rules | Read `DonationService`, add one new integration test for a rule (e.g. expired food cannot be requested), improve comments |
| 3 | Controllers / validation | Add 2 more requests to the Postman collection (e.g. register with a duplicate e-mail -> 409), export it again |
| 4 | Security / real time | Add a test for a security rule (e.g. donor cannot see another donor's donations -> 403), write `docs/SECURITY.md` in your own words |
| 5 | Front end / presentation | Replace the screenshots in the slides with your own data, fill in team names in the README and slides, tweak the UI text |

Everybody should be able to explain their part in the viva - that is the real point of the "all 5 must participate" rule.

## 5. Please do not fake it

Do not create commits in someone else's name (`--author`) or make empty commits just to fill the graph. The evaluators
can see the history, and the rule says all 5 members must participate. If two people really worked together on one
change, add a trailer to the commit message: `Co-authored-by: Name <their-github-email>`.
