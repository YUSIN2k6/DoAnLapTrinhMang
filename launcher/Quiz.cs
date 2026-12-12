using System;
using System.Diagnostics;
using System.IO;
using System.Reflection;
using System.Windows.Forms;

[assembly: AssemblyTitle("LAN Monitor - Student Quiz Launcher")]
[assembly: AssemblyDescription("Khởi động Ứng dụng Thi Trắc Nghiệm và Giám sát Sinh viên (Không bật Console)")]
[assembly: AssemblyProduct("LAN Monitor System")]
[assembly: AssemblyVersion("1.0.1.0")]
[assembly: AssemblyFileVersion("1.0.1.0")]

namespace LanMonitorLauncher
{
    static class QuizProgram
    {
        [STAThread]
        static void Main()
        {
            Application.EnableVisualStyles();
            Application.SetCompatibleTextRenderingDefault(false);

            string baseDir = AppDomain.CurrentDomain.BaseDirectory.TrimEnd('\\', '/');

            string studentJar = FindFirstExisting(baseDir, new string[] {
                @"lan-student\target\lan-student-1.0.1-jar-with-dependencies.jar",
                @"lan-student\target\lan-student-1.0.0-jar-with-dependencies.jar"
            });

            if (studentJar == null)
            {
                MessageBox.Show(
                    "Không tìm thấy gói thực thi Bài thi Sinh viên (lan-student/target/*.jar).\nVui lòng kiểm tra lại thư mục cài đặt!",
                    "LAN Monitor Exam - Lỗi khởi động",
                    MessageBoxButtons.OK,
                    MessageBoxIcon.Error);
                return;
            }

            string javaw = ResolveJavaw();

            try
            {
                ProcessStartInfo psi = new ProcessStartInfo();
                psi.FileName = javaw;
                psi.Arguments = "-Dfile.encoding=UTF-8 -jar \"" + studentJar + "\"";
                psi.WorkingDirectory = baseDir;
                psi.UseShellExecute = false;
                psi.CreateNoWindow = true;
                psi.WindowStyle = ProcessWindowStyle.Hidden;
                Process.Start(psi);
            }
            catch (Exception ex)
            {
                MessageBox.Show(
                    "Không thể khởi chạy Java Runtime (javaw.exe):\n" + ex.Message +
                    "\n\nVui lòng đảm bảo máy đã cài đặt Java (JDK 17 trở lên).",
                    "LAN Monitor Exam - Lỗi môi trường Java",
                    MessageBoxButtons.OK,
                    MessageBoxIcon.Error);
            }
        }

        private static string FindFirstExisting(string baseDir, string[] relativePaths)
        {
            foreach (string rel in relativePaths)
            {
                string full = Path.Combine(baseDir, rel);
                if (File.Exists(full)) return full;
            }
            return null;
        }

        private static string ResolveJavaw()
        {
            string[] roots = new string[] {
                @"C:\Program Files\Java",
                @"C:\Program Files\Eclipse Adoptium",
                @"C:\Program Files\Microsoft",
                @"C:\Program Files\BellSoft",
                @"C:\Program Files\Amazon Corretto",
                @"C:\Program Files\Zulu"
            };

            string[] preferredVersions = new string[] { "21", "22", "23", "24", "25", "17" };

            foreach (string ver in preferredVersions)
            {
                foreach (string root in roots)
                {
                    if (!Directory.Exists(root)) continue;
                    foreach (string dir in Directory.GetDirectories(root))
                    {
                        string folderName = Path.GetFileName(dir).ToLowerInvariant();
                        if (folderName.Contains(ver))
                        {
                            string candidate = Path.Combine(dir, @"bin\javaw.exe");
                            if (File.Exists(candidate)) return candidate;
                        }
                    }
                }
            }

            string javaHome = Environment.GetEnvironmentVariable("JAVA_HOME");
            if (!string.IsNullOrEmpty(javaHome))
            {
                string candidate = Path.Combine(javaHome, @"bin\javaw.exe");
                if (File.Exists(candidate)) return candidate;
            }

            return "javaw.exe";
        }
    }
}
