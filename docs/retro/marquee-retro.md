\# Marquee retro and Final Cut action items



This retro was held at the start of Final Cut, because no action items

were recorded after Marquee. It was written before any Final Cut code.



\## What went badly in Marquee

\- We used file copies as backups (before-merge, README.local-backup)

&#x20; instead of small commits.

\- Some changes were made locally but never committed or pushed.

\- Local README and DESIGN files drifted from the committed versions.



\## What went well

\- Marquee met the project requirements.

\- Tests and CI were in place (src/test and .github/workflows).



\## Action items for Final Cut

1\. Commit small and often. No "before-..." backup files. Git is the backup.

2\. One branch per piece of work, merged through a pull request.

3\. Pull main before starting any new branch, so local and remote match.

4\. Keep docs (README, ADRs) in the repo and update them in the same

&#x20;  pull request as the code they describe.



\## What we found when we revisited these

To be completed at the end of Final Cut.

