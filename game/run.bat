@echo off
cd /d "%~dp0"
if not exist out mkdir out
javac -encoding UTF-8 -d out ClickFeedback.java DemoPlayback.java GameFonts.java GameTheme.java TrainingGamePanel.java TrainingSummary.java NumberPuzzle.java BrainHammerSession.java BrainHammer.java
if errorlevel 1 (
    pause
    exit /b 1
)
xcopy /E /I /Y resources out >nul
if errorlevel 1 exit /b 1
java -cp out brainclassroom.game.BrainHammer
