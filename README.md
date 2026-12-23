[![Java](https://img.shields.io/badge/Java-17%2F21-blue.svg?logo=java)](https://adoptium.net/)
[![FreeBSD](https://img.shields.io/badge/FreeBSD-supported-red.svg?logo=freebsd)](https://www.freshports.org/java/openjdk17/)
[![GhostBSD](https://img.shields.io/badge/GhostBSD-supported-3f5cff.svg?logo=ghost)](https://www.ghostbsd.org/)
[![Linux](https://img.shields.io/badge/Linux-supported-green.svg?logo=linux)](https://openjdk.java.net/)
[![macOS](https://img.shields.io/badge/macOS-supported-lightgrey.svg?logo=apple)](https://adoptium.net/)
[![Windows](https://img.shields.io/badge/Windows-supported-blue?logo=windows&logoColor=white)](https://adoptium.net/)
[![Arch Linux](https://img.shields.io/badge/Arch-Linux-blue?logo=arch-linux&logoColor=white)](https://archlinux.org/packages/?q=openjdk)
[![Debian](https://img.shields.io/badge/Debian-supported-a80030.svg?logo=debian)](https://packages.debian.org/search?keywords=openjdk)
[![Fedora](https://img.shields.io/badge/Fedora-supported-294172.svg?logo=fedora)](https://src.fedoraproject.org/rpms/java-17-openjdk)
[![Gentoo](https://img.shields.io/badge/Gentoo-supported-54487a.svg?logo=gentoo)](https://packages.gentoo.org/packages/dev-java/openjdk)

---

Specs Developpement will come back soon.

# Specs :

### A Java application that displays detailed information about your PC's hardware.

**Modern view :**

![Modern view](modern.png)

**Classic view :**

![Classic view](img.png)

Switch between them with File > Settings > View.

# Features :

**Two views :** Modern shows every part of your PC as a tile and fits any window size; click a part for all its details. Classic is the original window: system, CPU, GPU and RAM.  
**All your hardware :** System, processor, graphics, memory, storage, displays, network, motherboard, battery and devices.  
**Live readings :** Load, clocks, temperatures, power and traffic, with graphs. The Sensors page keeps the lowest, highest and average of each.  
**Search :** Press Ctrl+F to find any detail. Click a value to copy it.  
**Reports :** Copy or save everything as text or JSON. Serial numbers and network addresses stay out unless you include them.  
**Auto Refresh :** Set intervals to automatically update displayed information.  
**Light and dark theme.**

Hardware is read by our own library, [Specs-API](https://github.com/qcom-toolbox/Specs-API).

On Windows, fan speeds, motherboard voltages and per-core temperatures need a kernel driver. Specs shows them when HWiNFO is running with *Shared Memory Support* on.  
On Linux and BSD, details about each memory module need root.

# Minimum Requirements :

🖥️ OS : Windows 7 or better / Linux 4.4 or better / Mac OS 10.11 or better  
⚙️ CPU : 64 bits CPU  
💾 RAM : 512 MO of RAM  
💿 Storage : 512 Mo of free space  
☕ Java : JDK 17 or better

# Project Status :

### Legend :
- ✅ Yes
- ❌ No
- ⚠️ Partial or Special Case
- 🟧 Not Available/Unknown

| OS                | Launch    | Installer | Standalone Version   | Icon | Stress Test | OS | CPU  | RAM  | VRAM  |
|-------------------|-----------|-----------|----------------------|------|-------------|----|------|------|-------|
| Windows           | ✅        | ✅        | ✅                  | ✅   | ✅          | ✅ | ✅  | ✅   | ✅    |
| Arch Linux        | ✅        | ✅        | ✅                  | ✅   | ✅          | ✅ | ✅  | ✅   | ✅    |
| Ubuntu            | ✅        | ✅        | ✅                  | ✅   | ✅          | ✅ | ✅  | ✅   | ✅    |
| Debian            | ✅        | ✅        | ✅                  | ✅   | ✅          | ✅ | ✅  | ✅   | ✅    |
| Fedora            | ✅        | ✅        | ✅                  | ✅   | ✅          | ✅ | ✅  | ✅   | ✅    |
| Gentoo Linux      | ✅        | ✅        | ✅                  | ✅   | ✅          | ✅ | ✅  | ✅   | ✅    |
| Mac OS            | ✅        | ✅        | ✅                  | ✅   | ✅          | ✅ | ✅  | ✅   | ✅    |
| BSD (Should Work) | ✅        | ✅        | ✅                  | ✅   | ✅          | ✅ | ✅  | ✅   | ✅    |

# Validation :

- the validation feature is a feature that allows you to display information from multiple PCs to create statistics.
![img_1.png](img_1.png)
- This feature requires a server to be used.  
- currently there is no official server available, but you can create one by using the guide [how to create you own Specs Server](https://github.com/enzo-quirici/Specs-Server/).

# Wayland Support :

The application now includes full automatic Wayland support. When running on a Wayland session, the app will automatically detect the display server and configure the necessary system properties for proper rendering.

**No manual configuration is required** - the app handles Wayland compatibility automatically.

If you encounter any display issues on Wayland, you can still manually force X11 backend by running:
```bash
GDK_BACKEND=x11 java -jar Specs.jar
```

# dependency :

## libjpeg turbo 8 :

This is a dependency that may be necessary to install the .deb file on certain Linux distributions based on Debian.

### Debian :

```bash
wget http://mirrors.kernel.org/ubuntu/pool/main/libj/libjpeg-turbo/libjpeg-turbo8_2.1.2-0ubuntu1_amd64.deb  
sudo apt install ./libjpeg-turbo8_2.1.2-0ubuntu1_amd64.deb
```

# Gneu Gneu On ne peut pas voir le stockage. / The app is ugly.

it's a choice, really not, but really not that I don't have the skills to do better.

Try Specs Plus By Nat 649 : https://github.com/nat649/SpecsPlus

# Build :

```bash
mvn package
```

This makes `target/Specs.jar`. Specs-API is included in `lib/repo`. To use a newer one, give it a new version number, add it there and change the version in `pom.xml`. With the same number, Maven keeps using the copy it already has.

# Licence :

GNU General Public License v3.0. See [LICENSE](LICENSE) and [THIRD-PARTY-LICENSES](THIRD-PARTY-LICENSES).

## Star History

<a href="https://www.star-history.com/?repos=qcom-toolbox%2FSpecs&type=date&legend=top-left">
 <picture>
   <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/chart?repos=qcom-toolbox/Specs&type=date&theme=dark&legend=top-left" />
   <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/chart?repos=qcom-toolbox/Specs&type=date&legend=top-left" />
   <img alt="Star History Chart" src="https://api.star-history.com/chart?repos=qcom-toolbox/Specs&type=date&legend=top-left" />
 </picture>
</a>

## Assets

- CPU icon created by Freepik - Flaticon
  https://www.flaticon.com/free-icon/cpu_1892518
