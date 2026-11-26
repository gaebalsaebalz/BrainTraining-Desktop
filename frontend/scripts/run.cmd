@echo off
setlocal EnableExtensions

for %%I in ("%~dp0..\..") do set "PROJECT_ROOT=%%~fI"
if defined BRAIN_TRAINING_BUILD_ROOT goto :custom_build_root
if not defined TEMP goto :temp_missing
set "RUN_BUILD_ROOT=%TEMP%\BrainTraining-build"
goto :build

:custom_build_root
for %%I in ("%BRAIN_TRAINING_BUILD_ROOT%") do set "RUN_BUILD_ROOT=%%~fI"

:build
set "BRAIN_TRAINING_JAVAC_EXE="
set "BRAIN_TRAINING_JAVA_EXE="
set "BRAIN_TRAINING_CLASSES_DIR="
set "BRAIN_TRAINING_BUILD_CALLED_BY_RUN=1"
call "%~dp0build.cmd" "%RUN_BUILD_ROOT%"
set "BUILD_EXIT=%ERRORLEVEL%"
set "BRAIN_TRAINING_BUILD_CALLED_BY_RUN="
if not "%BUILD_EXIT%"=="0" goto :build_failed
if not defined BRAIN_TRAINING_JAVA_EXE goto :missing_java
if not defined BRAIN_TRAINING_CLASSES_DIR goto :missing_classes

echo [BrainTraining] Starting with: "%BRAIN_TRAINING_JAVA_EXE%"
"%BRAIN_TRAINING_JAVA_EXE%" -cp "%BRAIN_TRAINING_CLASSES_DIR%" brainclassroom.frontend.FrontendApp %*
set "RUN_EXIT=%ERRORLEVEL%"
if not "%RUN_EXIT%"=="0" goto :application_failed
endlocal
exit /b 0

:temp_missing
set "RUN_BUILD_ROOT=(TEMP is not set)"
set "RUN_EXIT=1"
set "RUN_MESSAGE=The TEMP environment variable is not set."
goto :run_failed

:missing_java
set "RUN_EXIT=1"
set "RUN_MESSAGE=build.cmd did not return a Java executable."
goto :run_failed

:missing_classes
set "RUN_EXIT=1"
set "RUN_MESSAGE=build.cmd did not return a classes directory."
goto :run_failed

:application_failed
set "RUN_MESSAGE=The application stopped with an error."
goto :run_failed

:build_failed
echo.
echo [BrainTraining] BUILD ERROR: build.cmd returned exit code %BUILD_EXIT%.
echo [BrainTraining] build root: "%RUN_BUILD_ROOT%"
call :pause_on_error
set "RETURN_CODE=%BUILD_EXIT%"
endlocal & exit /b %RETURN_CODE%

:run_failed
echo.
echo [BrainTraining] RUN ERROR: %RUN_MESSAGE%
echo [BrainTraining] exit code: %RUN_EXIT%
if defined BRAIN_TRAINING_JAVAC_EXE echo [BrainTraining] javac: "%BRAIN_TRAINING_JAVAC_EXE%"
if defined BRAIN_TRAINING_JAVA_EXE echo [BrainTraining] java: "%BRAIN_TRAINING_JAVA_EXE%"
if defined BRAIN_TRAINING_CLASSES_DIR echo [BrainTraining] classes: "%BRAIN_TRAINING_CLASSES_DIR%"
echo [BrainTraining] build root: "%RUN_BUILD_ROOT%"
call :pause_on_error
set "RETURN_CODE=%RUN_EXIT%"
endlocal & exit /b %RETURN_CODE%

:pause_on_error
if /I "%BRAIN_TRAINING_NO_PAUSE%"=="1" exit /b 0
pause
exit /b 0
