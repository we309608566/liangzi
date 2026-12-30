add_library(dbf-c STATIC
    dbf.c
    ioapi/ioapi.c
)
target_include_directories(dbf-c PUBLIC
    ${CMAKE_CURRENT_SOURCE_DIR}
    ${CMAKE_CURRENT_SOURCE_DIR}/ioapi
)
target_compile_features(dbf-c PRIVATE c_std_99)

set_target_properties(dbf-c PROPERTIES POSITION_INDEPENDENT_CODE ON)
