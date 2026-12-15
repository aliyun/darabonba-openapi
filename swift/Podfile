source 'https://cdn.cocoapods.org/'
platform :ios, '13.0'

# Resolve and build the local SDK without an application project.
install! 'cocoapods', :integrate_targets => false

target 'AlibabacloudOpenApiConsumer' do
  use_frameworks!

  pod 'AlibabacloudOpenApi', :path => '.'
  pod 'AlibabaCloudCredentials',
      :git => 'https://github.com/aliyun/credentials-swift.git',
      :tag => '1.0.4'
  pod 'TeaUtils',
      :git => 'https://github.com/alibabacloud-sdk-swift/tea-utils.git',
      :tag => '1.1.1'
  pod 'TeaFileForm', :podspec => 'CocoaPods/TeaFileForm.podspec'
end
