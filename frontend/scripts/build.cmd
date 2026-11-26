@echo off
setlocal EnableExtensions

for %%I in ("%~dp0..\..") do set "PROJECT_ROOT=%%~fI"
if not "%~1"=="" goto :custom_build_root
set "BUILD_ROOT=%PROJECT_ROOT%\frontend\build"
goto :build_root_ready

:custom_build_root
for %%I in ("%~1") do set "BUILD_ROOT=%%~fI"

:build_root_ready
set "CLASSES_DIR=%BUILD_ROOT%\classes"
set "SOURCE_LIST=%BUILD_ROOT%\sources-windows.list"
cd /d "%PROJECT_ROOT%"
if not errorlevel 1 goto :project_root_ready
set "FAILURE_CODE=1"
set "FAILURE_MESSAGE=Cannot open the project directory."
goto :build_failed

:project_root_ready
set "JAVAC_EXE="
set "JAVA_EXE="
if defined JAVA_HOME call :try_javac "%JAVA_HOME%\bin\javac.exe"
if defined JAVAC_EXE goto :compiler_ready
for /f "delims=" %%J in ('where javac 2^>nul') do call :try_javac "%%~fJ"

:compiler_ready
if defined JAVAC_EXE goto :prepare_build
set "FAILURE_CODE=1"
set "FAILURE_MESSAGE=No JDK 21 or newer compiler was found."
goto :build_failed

:prepare_build
if exist "%CLASSES_DIR%" rmdir /s /q "%CLASSES_DIR%"
if not exist "%CLASSES_DIR%" goto :classes_removed
set "FAILURE_CODE=1"
set "FAILURE_MESSAGE=The previous classes directory could not be removed."
goto :build_failed

:classes_removed
if exist "%BUILD_ROOT%" goto :build_root_exists
mkdir "%BUILD_ROOT%"
if not errorlevel 1 goto :build_root_exists
set "FAILURE_CODE=1"
set "FAILURE_MESSAGE=The build directory could not be created."
goto :build_failed

:build_root_exists
mkdir "%CLASSES_DIR%"
if not errorlevel 1 goto :classes_ready
set "FAILURE_CODE=1"
set "FAILURE_MESSAGE=The classes directory could not be created."
goto :build_failed

:classes_ready
call :enable_utf8_output
if not errorlevel 1 goto :utf8_output_ready
call :restore_code_page
set "FAILURE_CODE=1"
set "FAILURE_MESSAGE=The Windows console could not switch to UTF-8."
goto :build_failed

:utf8_output_ready
type nul > "%SOURCE_LIST%"
if not errorlevel 1 goto :source_list_ready
call :restore_code_page
set "FAILURE_CODE=1"
set "FAILURE_MESSAGE=The Java source list could not be created."
goto :build_failed

:source_list_ready
set "SOURCE_WRITE_FAILED="
for /r "%PROJECT_ROOT%\frontend\src" %%F in (*.java) do call :write_source "%%~fF"
for /r "%PROJECT_ROOT%\src" %%F in (*.java) do call :write_source "%%~fF"
for /r "%PROJECT_ROOT%\game" %%F in (*.java) do call :write_game_source "%%~fF" "%%~nF"
call :restore_code_page
if not defined SOURCE_WRITE_FAILED goto :compile
set "FAILURE_CODE=1"
set "FAILURE_MESSAGE=A Java source path could not be written to the source list."
goto :build_failed

:compile
echo [BrainTraining] javac: "%JAVAC_EXE%"
echo [BrainTraining] java:  "%JAVA_EXE%"
echo [BrainTraining] build: "%CLASSES_DIR%"
"%JAVAC_EXE%" --release 21 -encoding UTF-8 -Xlint:all -d "%CLASSES_DIR%" @"%SOURCE_LIST%"
set "BUILD_EXIT=%ERRORLEVEL%"
if "%BUILD_EXIT%"=="0" goto :copy_resources
set "FAILURE_CODE=%BUILD_EXIT%"
set "FAILURE_MESSAGE=Java compilation failed."
goto :build_failed

:copy_resources
copy /Y "%PROJECT_ROOT%\frontend\resources\knowledge-questions.txt" "%CLASSES_DIR%\knowledge-questions.txt" >nul
if errorlevel 1 (
    set "FAILURE_CODE=1"
    set "FAILURE_MESSAGE=The bundled knowledge question bank could not be copied."
    goto :build_failed
)
xcopy /E /I /Y "%PROJECT_ROOT%\game\resources" "%CLASSES_DIR%" >nul
if errorlevel 1 (
    set "FAILURE_CODE=1"
    set "FAILURE_MESSAGE=The bundled game font could not be copied."
    goto :build_failed
)
goto :build_succeeded

:build_succeeded
endlocal & set "BRAIN_TRAINING_JAVAC_EXE=%JAVAC_EXE%" & set "BRAIN_TRAINING_JAVA_EXE=%JAVA_EXE%" & set "BRAIN_TRAINING_CLASSES_DIR=%CLASSES_DIR%"
exit /b 0

:try_javac
if defined JAVAC_EXE exit /b 0
if not exist "%~1" exit /b 0
"%~1" --release 21 -version >nul 2>&1
if errorlevel 1 exit /b 0
for %%I in ("%~f1") do set "JAVA_CANDIDATE=%%~dpIjava.exe"
if not exist "%JAVA_CANDIDATE%" exit /b 0
"%JAVA_CANDIDATE%" -version >nul 2>&1
if errorlevel 1 exit /b 0
call :java_supports_21 "%JAVA_CANDIDATE%"
if errorlevel 1 exit /b 0
set "JAVAC_EXE=%~f1"
set "JAVA_EXE=%JAVA_CANDIDATE%"
exit /b 0

:java_supports_21
set "JAVA_SPEC_VERSION="
set "JAVA_MAJOR="
set "JAVA_MAJOR_NUMBER="
for /f "tokens=3" %%V in ('call "%~1" -XshowSettings:properties -version 2^>^&1 ^| findstr /c:"java.specification.version ="') do set "JAVA_SPEC_VERSION=%%V"
if not defined JAVA_SPEC_VERSION exit /b 1
for /f "tokens=1 delims=." %%V in ("%JAVA_SPEC_VERSION%") do set "JAVA_MAJOR=%%V"
set /a JAVA_MAJOR_NUMBER=%JAVA_MAJOR% >nul 2>&1
if errorlevel 1 exit /b 1
if %JAVA_MAJOR_NUMBER% LSS 21 exit /b 1
exit /b 0

:enable_utf8_output
set "ORIGINAL_CODE_PAGE="
for /f "tokens=2 delims=:" %%C in ('chcp') do set "ORIGINAL_CODE_PAGE=%%C"
set "ORIGINAL_CODE_PAGE=%ORIGINAL_CODE_PAGE: =%"
if not defined ORIGINAL_CODE_PAGE exit /b 1
chcp 65001 >nul
exit /b %ERRORLEVEL%

:restore_code_page
if defined ORIGINAL_CODE_PAGE chcp %ORIGINAL_CODE_PAGE% >nul
set "ORIGINAL_CODE_PAGE="
exit /b 0

:write_game_source
set "SOURCE_NAME=%~2"
if /I "%SOURCE_NAME:~-4%"=="Test" exit /b 0
call :write_source "%~1"
exit /b 0

:write_source
set "SOURCE_PATH=%~f1"
set "SOURCE_PATH=%SOURCE_PATH:\=/%"
echo "%SOURCE_PATH%">>"%SOURCE_LIST%"
if errorlevel 1 set "SOURCE_WRITE_FAILED=1"
exit /b 0

:build_failed
echo.
echo [BrainTraining] BUILD ERROR: %FAILURE_MESSAGE%
echo [BrainTraining] exit code: %FAILURE_CODE%
if defined JAVAC_EXE goto :report_selected_jdk
echo [BrainTraining] javac: compatible compiler not found
if defined JAVA_HOME echo [BrainTraining] JAVA_HOME: "%JAVA_HOME%"
goto :report_build_path

:report_selected_jdk
echo [BrainTraining] javac: "%JAVAC_EXE%"
echo [BrainTraining] java:  "%JAVA_EXE%"

:report_build_path
echo [BrainTraining] classes: "%CLASSES_DIR%"
echo [BrainTraining] source list: "%SOURCE_LIST%"
call :pause_on_error
set "RETURN_CODE=%FAILURE_CODE%"
endlocal & exit /b %RETURN_CODE%

:pause_on_error
if /I "%BRAIN_TRAINING_BUILD_CALLED_BY_RUN%"=="1" exit /b 0
if /I "%BRAIN_TRAINING_NO_PAUSE%"=="1" exit /b 0
pause
exit /b 0
