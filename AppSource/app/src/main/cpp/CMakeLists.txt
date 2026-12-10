cmake_minimum_required(VERSION 3.22.1)
project("zoyakernel_ioctl")

add_library(zoyakernel_ioctl SHARED
    ZoyaKernelIoctl.c
    ZoyaShell.c
    SusfsDetect.c
    ZoyaKernelBootEditor.c
    ModuleDetection.c
    FindGovernor.c
)

target_link_libraries(zoyakernel_ioctl android log)
