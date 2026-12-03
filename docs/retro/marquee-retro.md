\# Marquee retro and Final Cut action items



This retro was held at the start of Final Cut, because no action items

were recorded after Marquee. It was written before any Final Cut code.

Effie's notes were committed first. Raphael's and Tabitha's input was

added in a follow-up commit, also before any Final Cut code.



\---



\## 1. Retro input



\### Effie

\*\*What went badly\*\*

\- We used file copies as backups (before-merge, README.local-backup)

&#x20; instead of small commits.

\- Some changes were made locally but never committed or pushed.

\- Local README and DESIGN files drifted from the committed versions.



\*\*What went well\*\*

\- Marquee met the project requirements.

\- Tests and CI were in place (src/test and .github/workflows).



\### Raphael

\*\*What went badly\*\*

\- Team members didn't fully understand the project and what the

&#x20; reviewers were looking for.



\*\*What went well\*\*

\- Communication and kujituma (self-drive, putting in the effort).



\*\*What to do differently in Final Cut\*\*

\- Understand the project first, before we start building.



\### Tabitha

\*\*What went badly\*\*

\- Nothing went wrong from her side. The team was coordinated and

&#x20; everyone did their part.



\*\*What went well\*\*

\- Communication and commitment helped the team move smoothly.



\*\*What to do differently in Final Cut\*\*

\- Before starting an assignment, hold a 30-minute meeting to discuss

&#x20; what the project is about, then divide the work among ourselves.



\---



\## 2. Action items for Final Cut



1\. Commit small and often. No "before-..." backup files. Git is the

&#x20;  backup.

2\. One branch per piece of work, merged through a pull request.

3\. Pull main before starting any new branch, so local and remote match.

4\. Keep docs (README, ADRs) in the repo and update them in the same

&#x20;  pull request as the code they describe.

5\. Read the project brief together and make sure everyone understands

&#x20;  it and the review expectations before any code is written.

6\. Before each assignment, hold a 30-minute kickoff meeting to go over

&#x20;  what the project is about, then divide the work.



\---



\## 3. What we found when we revisited these



Reviewed on 2026-12-03, after the work was merged.

1. Commit small and often: Done. The history has many small commits with clear messages, and no backup files were committed.
2. One branch per piece, merged through a pull request: Done. Every change reached main through a pull request.
3. Pull main before starting a new branch: Mostly done. The migrations branch had to merge main in before it could be merged.
4. Keep docs in the same pull request as the code: Partly done. API.md was updated with the genre_ids change, but the README setup notes were updated in a separate pull request after migrations, logging and CI had merged.
5. Read the brief together before coding: The work was divided into three parts (A, B and C) before any code was written.
6. Hold a 30-minute kickoff meeting: The work was divided at the start. We did not record whether this was a separate meeting.

