#include "dbc_loader.h"
#include "paradox_probe.h"
#include <iostream>
#include <array>
#include <filesystem>
#include <fstream>
#include <string>
int main(int argc,char** argv) {
 if(argc!=3) { std::cerr<<"usage: database_format_probe Monster.DB Magic.DB\n"; return 2; }
 for(int i=1;i<argc;++i) {
  Paradox7Header h{};
  if(!ReadParadox7Header(argv[i],&h)) { std::cerr<<"Paradox 7 header/field directory rejected: "<<argv[i]<<"\n"; return 1; }
  if(h.fields.size()!=h.fieldCount || h.fieldNames.size()!=h.fieldCount) return 1;
  const std::string requiredA=i==1?"Appr":"Effect";
  const std::string requiredB=i==1?"Name":"MagName";
  bool foundA=false,foundB=false;
  for(const auto& name:h.fieldNames) { foundA|=name==requiredA; foundB|=name==requiredB; }
  if(!foundA || !foundB) { std::cerr<<"required field names missing in "<<argv[i]<<"\\n"; return 1; }
  std::uint32_t sum=0; for(const auto& f:h.fields) sum+=f.storageSize;
  if(sum!=h.recordSize) return 1;
  std::vector<std::vector<std::uint8_t>> records;
  if(!ReadParadox7Records(argv[i],h,&records) || records.size()!=h.recordCount) {
   std::cerr<<"record block chain rejected: "<<argv[i]<<"\\n"; return 1;
  }
  const auto kind=i==1?DbcTableKind::Monster:DbcTableKind::Magic;
  const auto json=LoadDbcTableJson(argv[i],kind);
  const std::string expected = i==1
      ? "\"id\":71,\"name\":\"Arch\""
      : "\"id\":1,\"name\":\"Fireball\"";
  const std::string expectedValue = i==1 ? "\"HP\":2000" : "\"Effect\":1";
  if(json.find("\"format\":\"Paradox 7\"")==std::string::npos ||
     json.find("\"codePage\":949")==std::string::npos ||
     json.find(expected)==std::string::npos ||
     json.find(expectedValue)==std::string::npos ||
     json.find("\"rows\":[{")==std::string::npos ||
     json.find("\"error\":\"\"")==std::string::npos) {
   std::cerr<<"decoded first row mismatch in "<<argv[i]<<"\\n"<<json<<"\\n";
   return 1;
  }
  std::cout<<argv[i]<<": Paradox 7 recordSize="<<h.recordSize
           <<" fields="<<h.fields.size()<<" records="<<h.recordCount<<"\n";
  std::size_t fieldOffset=0;
  for(std::size_t f=0;f<h.fields.size();++f) {
   std::cout<<"FIELD "<<h.fieldNames[f]<<" type="<<static_cast<unsigned>(h.fields[f].type)
            <<" size="<<h.fields[f].storageSize<<" offset="<<fieldOffset<<"\n";
   fieldOffset+=h.fields[f].storageSize;
  }
  if(!records.empty()) {
   std::cout<<"FIRST_ROW_HEX";
   for(std::size_t b=0;b<records.front().size();++b) {
    static const char hex[]="0123456789abcdef";
    const auto value=records.front()[b];
    std::cout<<hex[value>>4]<<hex[value&15];
   }
   std::cout<<"\n";
  }
 }
 // Exercise the header-declared CP949 path with a temporary copy. The
 // repository fixture remains untouched; only the copied first Alpha field
 // is replaced with the known CP949 bytes for "마법사".
 const auto cp949Path = std::filesystem::temp_directory_path() / "ybmir2-cp949-probe.db";
 std::filesystem::copy_file(argv[1], cp949Path,
     std::filesystem::copy_options::overwrite_existing);
 {
  std::fstream file(cp949Path, std::ios::binary | std::ios::in | std::ios::out);
  if(!file) return 1;
  file.seekp(2048 + 6);
  const std::array<unsigned char,7> koreanName{{0xb8,0xb6,0xb9,0xfd,0xbb,0xe7,0x00}};
  file.write(reinterpret_cast<const char*>(koreanName.data()),
             static_cast<std::streamsize>(koreanName.size()));
  if(!file) return 1;
 }
 const auto cp949Json = LoadDbcTableJson(cp949Path.string(), DbcTableKind::Monster);
 std::filesystem::remove(cp949Path);
 if(cp949Json.find("\"name\":\"마법사\"")==std::string::npos) {
  std::cerr<<"CP949 Alpha field conversion failed\\n";
  return 1;
 }
 return 0;
}
