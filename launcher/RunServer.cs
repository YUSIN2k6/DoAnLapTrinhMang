using System;
using System.Diagnostics;
using System.IO;
using System.Net.Sockets;
using System.Reflection;
using System.Threading;
using System.Windows.Forms;

[assembly: AssemblyTitle("LAN Monitor - Server & Admin Launcher")]
[assembly: AssemblyDescription("Khởi động ngầm Server Hub và Giao diện Giám thị (Không bật Console)")]
[assembly: AssemblyProduct("LAN Monitor System")]
[assembly: AssemblyVersion("1.0.1.0")]
[assembly: AssemblyFileVersion("1.0.1.0")]

namespace LanMonitorLauncher
{
    static class RunServerProgram
    {
        [STAThread]
        static void Main()
        {
            Application.EnableVisualStyles();
            Application.SetCompatibleTextRenderingDefault(false);

            string baseDir = AppDomain.CurrentDomain.BaseDirectory.TrimEnd('\\', '/');

            string serverJar = FindFirstExisting(baseDir, new string[] {
                @"lan-server\target\lan-server-0.0.3-SNAPSHOT.jar",
                @"lan-server\target\lan-server-0.0.2-SNAPSHOT.jar",
                @"lan-server\target\lan-server-0.0.1-SNAPSHOT.jar"
            });

            string adminJar = FindFirstExisting(baseDir, new string[] {
                @"lan-admin\target\lan-admin-1.0.1-jar-with-dependencies.jar",
                @"lan-admin\target\lan-admin-1.0.0-jar-with-dependencies.jar"
            });

            if (serverJar == null)
            {
                MessageBox.Show(
                    "Không tìm thấy gói thực thi Server (lan-server/target/*.jar).\nVui lòng kiểm tra lại thư mục cài đặt!",
                    "LAN Monitor - Lỗi khởi động",
                    MessageBoxButtons.OK,
                    MessageBoxIcon.Error);
                return;
            }

            if (adminJar == null)
            {
                MessageBox.Show(
                    "Không tìm thấy gói thực thi Giám thị (lan-admin/target/*.jar).\nVui lòng kiểm tra lại thư mục cài đặt!",
                    "LAN Monitor - Lỗi khởi động",
                    MessageBoxButtons.OK,
                    MessageBoxIcon.Error);
                return;
            }

            string javaw21 = ResolveJavaw(true);
            string javawAny = ResolveJavaw(false);

            try
            {
                // 1. Khởi động ngầm Server Hub (Port 9999) nếu chưa chạy
                if (!IsPortListening("127.0.0.1", 9999))
                {
                    StartHiddenJava(javaw21, serverJar, baseDir);

                    // Chờ thông minh tối đa 7 giây đến khi cổng 9999 sẵn sàng
                    for (int i = 0; i < 28; i++)
                    {
                        Thread.Sleep(250);
                        if (IsPortListening("127.0.0.1", 9999))
                        {
                            break;
                        }
                    }
                }

                // 2. Khởi động ngầm Giao diện Quản trị Giám thị (lan-admin)
                StartHiddenJava(javawAny, adminJar, baseDir);
            }
            catch (Exception ex)
            {
                MessageBox.Show(
                    "Không thể khởi chạy Java Runtime (javaw.exe):\n" + ex.Message +
                    "\n\nVui lòng đảm bảo máy đã cài đặt JDK 21.",
                    "LAN Monitor - Lỗi môi trường Java",
                    MessageBoxButtons.OK,
                    MessageBoxIcon.Error);
            }
        }

        private static void StartHiddenJava(string javawPath, string jarPath, string workingDir)
        {
            ProcessStartInfo psi = new ProcessStartInfo();
            psi.FileName = javawPath;
            psi.Arguments = "-Dfile.encoding=UTF-8 -jar \"" + jarPath + "\"";
            psi.WorkingDirectory = workingDir;
            psi.UseShellExecute = false;
            psi.CreateNoWindow = true;
            psi.WindowStyle = ProcessWindowStyle.Hidden;
            Process.Start(psi);
        }

        private static bool IsPortListening(string host, int port)
        {
            try
            {
                using (TcpClient client = new TcpClient())
                {
                    IAsyncResult result = client.BeginConnect(host, port, null, null);
                    bool success = result.AsyncWaitHandle.WaitOne(TimeSpan.FromMilliseconds(200));
                    if (!success) return false;
                    client.EndConnect(result);
                    return true;
                }
            }
            catch
            {
                return false;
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

        private static string ResolveJavaw(bool requireJdk21Plus)
        {
            string[] roots = new string[] {
                @"C:\Program Files\Java",
                @"C:\Program Files\Eclipse Adoptium",
                @"C:\Program Files\Microsoft",
                @"C:\Program Files\BellSoft",
                @"C:\Program Files\Amazon Corretto",
                @"C:\Program Files\Zulu"
            };

            string[] preferredVersions = requireJdk21Plus
                ? new string[] { "21", "22", "23", "24", "25" }
                : new string[] { "21", "22", "23", "24", "25", "17" };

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
