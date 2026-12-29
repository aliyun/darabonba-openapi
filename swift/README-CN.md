[English](README.md) | 简体中文

![](https://aliyunsdk-pages.alicdn.com/icons/AlibabaCloud.svg)

## Alibaba Cloud Tea Util for Swift

## 依赖

- iOS 13.3+ / macOS 10.15+
- Xcode 11.3+
- Swift 5.6

## 安装

从 Core 1.2.0 起，新生成的产品客户端会在解析服务地址后登记产品版本和地址来源。先发布 Core，再升级产品 SDK。仅升级 Core 时，已有产品包保留原有 User-Agent 格式。

### CocoaPods

[CocoaPods](https://cocoapods.org) 是 Cocoa 项目管理工具。请访问其官方网站获取关于 CocoaPods 的使用和安装说明。要使用 CocoaPods 将 `AlibabacloudOpenApi` 集成到你的 Xcode 项目中，需要在 `Podfile` 中定义以下内容:

```ruby
pod 'AlibabacloudOpenApi', '~> 1.2.0'
```

要从 Git 安装 `AlibabaCloudCredentials` 1.0.4，请在应用 `Podfile` 的同一 `target` 中添加下方的凭证库声明。如果使用当前版本的 `AlibabacloudOpenApi`，也要加上后两项。将 [TeaFileForm.podspec](CocoaPods/TeaFileForm.podspec) 复制到应用 `Podfile` 所在目录的 `CocoaPods/` 子目录，然后运行 `pod install`。这个 podspec 从官方 `1.0.4` 标签下载 `TeaFileForm`，并按 SwiftPM 的版本范围允许使用 `Tea` 1.1.0。

```ruby
pod 'AlibabaCloudCredentials',
    :git => 'https://github.com/aliyun/credentials-swift.git',
    :tag => '1.0.4'
pod 'TeaUtils',
    :git => 'https://github.com/alibabacloud-sdk-swift/tea-utils.git',
    :tag => '1.1.1'
pod 'TeaFileForm', :podspec => 'CocoaPods/TeaFileForm.podspec'
```

如需验证当前检出的 SDK，在 `swift` 目录运行 `pod install`。仓库内的 `Podfile` 已配置本地 `AlibabacloudOpenApi` 源码和以上依赖。

### Carthage

要使用 [Carthage](https://github.com/Carthage/Carthage) 将 Tea 集成到你的 Xcode 项目中，需要在 `Cartfile` 中定义以下内容:

```ogdl
github "alibabacloud-sdk-swift/darabonba-openapi" "1.2.0"
```

### Swift 包管理工具

要使用 [Swift Package Manager](https://swift.org/package-manager/) 将 `AlibabacloudOpenApi` 集成到你的 Xcode 项目中，请将 `AlibabacloudOpenApi` 添加至你的 `Package.swift` 文件的 dependencies 数组内容中:

```swift
dependencies: [
    .package(url: "https://github.com/alibabacloud-sdk-swift/darabonba-openapi.git", from: "1.2.0")
]
```

另外，还需要在 `target` 的 `dependencies` 中添加 `"AlibabacloudOpenApi"`，如下：

```swift
.target(
    name: "<your-project-name>",
    dependencies: [
        "AlibabacloudOpenApi",
    ]),
```

## 问题

[提交 Issue](https://github.com/alibabacloud-sdk-swift/darabonba-openapi/issues/new)，不符合指南的问题可能会立即关闭。

## 发行说明

每个版本的详细更改记录在[发行说明](./ChangeLog.txt)中。

## 相关

* [最新源码](https://github.com/alibabacloud-sdk-swift/darabonba-openapi/tree/master/swift)

## 许可证

[Apache-2.0](http://www.apache.org/licenses/LICENSE-2.0)

Copyright (c) 2009-present, Alibaba Cloud All rights reserved.
