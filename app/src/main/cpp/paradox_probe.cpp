#include "paradox_probe.h"
#include <array>
#include <fstream>
#include <limits>
#include <utility>
namespace {
std::uint16_t Le16(const std::uint8_t* b) {
 return static_cast<std::uint16_t>(b[0]) |
        static_cast<std::uint16_t>(static_cast<std::uint16_t>(b[1]) << 8);
}
std::uint32_t Le32(const std::uint8_t* b) {
 return static_cast<std::uint32_t>(b[0]) |
        (static_cast<std::uint32_t>(b[1]) << 8) |
        (static_cast<std::uint32_t>(b[2]) << 16) |
        (static_cast<std::uint32_t>(b[3]) << 24);
}
std::uint16_t StorageWidth(std::uint8_t type, std::uint8_t size) {
 switch(type) {
  case 0x01: case 0x0C: case 0x0D: case 0x0E: case 0x0F: case 0x10: case 0x18: return size;
  case 0x02: case 0x04: case 0x14: case 0x16: return 4;
  case 0x03: return 2;
  case 0x05: case 0x06: case 0x15: return 8;
  case 0x09: return 1;
  case 0x17: return 17;
  default: return 0;
 }
}
}
bool ReadParadox7Header(const std::string& path, Paradox7Header* header) {
 if(!header) return false;
 std::ifstream in(path,std::ios::binary);
 if(!in) return false;
 std::array<std::uint8_t,0x80> b{};
 in.read(reinterpret_cast<char*>(b.data()),static_cast<std::streamsize>(b.size()));
 if(in.gcount()!=static_cast<std::streamsize>(b.size())) return false;
 const auto recordSize=Le16(b.data());
 const auto headerSize=Le16(b.data()+2);
 const auto tableType=b[4], blockSize=b[5];
 const auto recordCount=Le32(b.data()+6);
 const auto fieldCount=Le16(b.data()+0x21);
 const auto version=b[0x39];
 if(recordSize==0 || headerSize!=2048 || (tableType!=0 && tableType!=2) ||
    blockSize==0 || blockSize>32 || fieldCount==0 || fieldCount>255 ||
    version!=0x0C || Le32(b.data()+0x5C)!=0) return false;
 if(0x78ULL+2ULL*fieldCount>headerSize) return false;
 in.seekg(0x78,std::ios::beg);
 std::vector<std::uint8_t> raw(static_cast<std::size_t>(fieldCount)*2);
 in.read(reinterpret_cast<char*>(raw.data()),static_cast<std::streamsize>(raw.size()));
 if(in.gcount()!=static_cast<std::streamsize>(raw.size())) return false;
 std::vector<Paradox7Field> fields;
 fields.reserve(fieldCount);
 std::uint64_t sum=0;
 for(std::size_t i=0;i<fieldCount;++i) {
  const auto type=raw[2*i], size=raw[2*i+1];
  const auto width=StorageWidth(type,size);
  if(width==0) return false;
  sum+=width;
  if(sum>std::numeric_limits<std::uint16_t>::max()) return false;
  fields.push_back({type,size,width});
 }
 if(sum!=recordSize) return false;
 // Paradox 7 extends the table-name slot to 261 bytes. After the
 // descriptors: one table-name pointer, one 4-byte pointer per field,
 // the table-name area, then NUL-terminated field names.
 const std::uint64_t namesOffset=0x78ULL+2ULL*fieldCount+4ULL+
                                4ULL*fieldCount+261ULL;
 if(namesOffset>=headerSize) return false;
 in.seekg(static_cast<std::streamoff>(namesOffset),std::ios::beg);
 std::vector<std::string> fieldNames;
 fieldNames.reserve(fieldCount);
 for(std::size_t i=0;i<fieldCount;++i) {
  std::string name;
  bool terminated=false;
  for(std::size_t n=0;n<26;++n) {
   char ch=0;
   if(!in.get(ch)) return false;
   if(ch=='\0') { terminated=true; break; }
   const auto byte=static_cast<unsigned char>(ch);
   if(byte<0x20 || byte>0x7e) return false;
   name.push_back(ch);
  }
  if(!terminated || name.empty() || name.size()>25) return false;
  for(const auto& prior:fieldNames) if(prior==name) return false;
  fieldNames.push_back(std::move(name));
 }
 in.seekg(0,std::ios::end);
 if(in.tellg()<static_cast<std::streamoff>(headerSize)) return false;
 header->recordSize=recordSize; header->headerSize=headerSize;
 header->tableType=tableType; header->blockSizeKiB=blockSize;
 header->recordCount=recordCount; header->fieldCount=fieldCount;
 header->physicalBlockCount=Le16(b.data()+0x0C);
 header->firstBlock=Le16(b.data()+0x0E); header->lastBlock=Le16(b.data()+0x10);
 header->dosCodePage=Le16(b.data()+0x6A);
 header->version=version; header->fields=std::move(fields);
 header->fieldNames=std::move(fieldNames);
 return true;
}

bool ReadParadox7Records(const std::string& path, const Paradox7Header& header,
                         std::vector<std::vector<std::uint8_t>>* records) {
 if(!records || header.recordSize==0 || header.blockSizeKiB==0 ||
    header.physicalBlockCount==0 || header.firstBlock==0 ||
    header.lastBlock==0) return false;
 std::ifstream in(path,std::ios::binary);
 if(!in) return false;
 in.seekg(0,std::ios::end);
 const auto fileEnd=in.tellg();
 if(fileEnd<static_cast<std::streamoff>(header.headerSize)) return false;
 const std::uint64_t blockBytes=static_cast<std::uint64_t>(header.blockSizeKiB)*1024ULL;
 const std::uint64_t dataBytes=static_cast<std::uint64_t>(fileEnd)-header.headerSize;
 if(blockBytes<6 || dataBytes%blockBytes!=0 ||
    dataBytes/blockBytes!=header.physicalBlockCount) return false;
 const auto blockCount=header.physicalBlockCount;
 if(header.firstBlock>blockCount || header.lastBlock>blockCount) return false;
 std::vector<std::vector<std::uint8_t>> decoded;
 decoded.reserve(header.recordCount);
 std::vector<bool> visited(static_cast<std::size_t>(blockCount)+1,false);
 std::uint16_t current=header.firstBlock, expectedPrev=0;
 std::uint64_t total=0;
 bool reachedLast=false;
 while(current!=0) {
  if(current>blockCount || visited[current]) return false;
  visited[current]=true;
  const std::uint64_t offset=static_cast<std::uint64_t>(header.headerSize)+
                             static_cast<std::uint64_t>(current-1)*blockBytes;
  in.seekg(static_cast<std::streamoff>(offset),std::ios::beg);
  std::array<std::uint8_t,6> blockHeader{};
  in.read(reinterpret_cast<char*>(blockHeader.data()),6);
  if(in.gcount()!=6) return false;
  const auto next=Le16(blockHeader.data());
  const auto prev=Le16(blockHeader.data()+2);
  const auto addRaw=Le16(blockHeader.data()+4);
  const auto addDataSize=static_cast<std::int16_t>(addRaw);
  if(prev!=expectedPrev || (next>blockCount)) return false;
  std::uint32_t count=0;
  if(addDataSize==-static_cast<std::int32_t>(header.recordSize)) count=0;
  else {
   if(addDataSize<0 || addDataSize%header.recordSize!=0) return false;
   count=static_cast<std::uint32_t>(addDataSize/header.recordSize)+1;
  }
  const std::uint64_t payloadBytes=static_cast<std::uint64_t>(count)*header.recordSize;
  if(payloadBytes>blockBytes-6 || total+count>header.recordCount) return false;
  for(std::uint32_t i=0;i<count;++i) {
   std::vector<std::uint8_t> record(header.recordSize);
   in.read(reinterpret_cast<char*>(record.data()),header.recordSize);
   if(in.gcount()!=static_cast<std::streamsize>(header.recordSize)) return false;
   decoded.push_back(std::move(record));
  }
  total+=count;
  if(current==header.lastBlock) reachedLast=true;
  expectedPrev=current;
  current=next;
  if(current==0 && !reachedLast) return false;
 }
 if(!reachedLast || total!=header.recordCount) return false;
 records->swap(decoded);
 return true;
}
