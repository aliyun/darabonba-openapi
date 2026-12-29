using System;
using System.Diagnostics;
using System.IO;
using System.Reflection;
using System.Reflection.Emit;
using AlibabaCloud.OpenApiClient;
using Xunit;

namespace OpenApiClientUnitTests
{
    public class UtilsFileVersionTest
    {
        private static string ReadDiskFileVersion(Assembly assembly)
        {
            var version = FileVersionInfo.GetVersionInfo(assembly.Location);
            return string.Format("{0}.{1}.{2}", version.FileMajorPart, version.FileMinorPart, version.FileBuildPart);
        }

        private static Assembly CreateDynamicAssembly(Version assemblyVersion, bool addFileVersionAttribute, string fileVersionValue)
        {
            AssemblyName assemblyName = new AssemblyName("DynamicFileVersionAssembly_" + Guid.NewGuid().ToString("N"));
            assemblyName.Version = assemblyVersion;
#if NETFRAMEWORK
            AssemblyBuilder builder = AppDomain.CurrentDomain.DefineDynamicAssembly(assemblyName, AssemblyBuilderAccess.Run);
#else
            AssemblyBuilder builder = AssemblyBuilder.DefineDynamicAssembly(assemblyName, AssemblyBuilderAccess.Run);
#endif
            if (addFileVersionAttribute)
            {
                ConstructorInfo ctor = typeof(AssemblyFileVersionAttribute).GetConstructor(new Type[] { typeof(string) });
                CustomAttributeBuilder attributeBuilder = new CustomAttributeBuilder(ctor, new object[] { fileVersionValue });
                builder.SetCustomAttribute(attributeBuilder);
            }
            return builder;
        }

        [Fact]
        public void EmptyLocationReadsFileVersionFromMetadata()
        {
            Assembly coreAssembly = typeof(Utils).Assembly;
            Assert.Equal(ReadDiskFileVersion(coreAssembly), Utils.GetFileVersion(coreAssembly, string.Empty));
        }

        [Fact]
        public void NormalBuildKeepsFileVersionFromLocation()
        {
            Assembly coreAssembly = typeof(Utils).Assembly;
            Assert.False(string.IsNullOrEmpty(coreAssembly.Location));

            Assert.Equal(ReadDiskFileVersion(coreAssembly), Utils.GetFileVersion(coreAssembly, coreAssembly.Location));
        }

        [Fact]
        public void MissingFileVersionAttributeFallsBackToAssemblyVersion()
        {
            Assembly withoutAttribute = CreateDynamicAssembly(new Version(1, 2, 3, 4), false, null);

            Assert.Equal("1.2.3", Utils.GetFileVersion(withoutAttribute, string.Empty));
        }

        [Fact]
        public void InvalidFileVersionAttributeFallsBackToAssemblyVersion()
        {
            Assembly withInvalidAttribute = CreateDynamicAssembly(new Version(7, 8, 9, 0), true, "not-a-version");

            Assert.Equal("7.8.9", Utils.GetFileVersion(withInvalidAttribute, string.Empty));
        }

        [Fact]
        public void UserAgentCarriesFileVersionAndUnchangedShape()
        {
            string expectedVersion = ReadDiskFileVersion(typeof(Utils).Assembly);
            string userAgent = Utils.GetUserAgent(null);

            Assert.True(userAgent.StartsWith("AlibabaCloud ("));
            Assert.Contains(" Core/" + expectedVersion + " TeaDSL/2", userAgent);

            string withCustom = Utils.GetUserAgent("custom-agent");
            Assert.True(withCustom.EndsWith(" custom-agent"));
            Assert.True(withCustom.Contains("TeaDSL/2"));
        }

        [Fact]
        public void UserAgentWithAnAssemblyWithoutAFileLocationKeepsTheSameValue()
        {
            Assembly diskAssembly = typeof(Utils).Assembly;
            Assembly inMemoryAssembly = Assembly.Load(File.ReadAllBytes(diskAssembly.Location));
            Assert.Equal(string.Empty, inMemoryAssembly.Location);

            MethodInfo getUserAgent = inMemoryAssembly.GetType(typeof(Utils).FullName).GetMethod("GetUserAgent");
            string userAgent = (string)getUserAgent.Invoke(null, new object[] { "custom-agent" });

            Assert.Equal(Utils.GetUserAgent("custom-agent"), userAgent);
        }
    }
}
