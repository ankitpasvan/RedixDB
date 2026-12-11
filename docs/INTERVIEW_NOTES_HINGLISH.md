# RedixDB - Interview Notes (Hinglish)

Ye notes project ke saath-saath update hongi. Har phase ke baad yahan likha jayega ki kya banaya, kyun banaya, aur interview me isko kaise samjhana hai.

Sach wali baat pehle: Abhi tak sirf project setup aur build success hua hai. Storage engine, TCP server aur Redis commands abhi bane nahi hain. Interview me wahi bolna hai jo sach me ban chuka hai.

## 30 second me project kaise batana hai

Sir, RedixDB ek Redis-inspired in-memory database hai jo main Java 21 me bilkul scratch se bana raha hun. Isme main koi ready-made Redis server ya Redis client use nahi kar raha. Pehle main in-memory key-value storage banaunga, phir command engine, RESP protocol aur TCP server, uske baad expiry, data structures, persistence aur eviction. Mera maksad sirf CRUD banana nahi hai, database ke andar kaam kaise hota hai, ye samajhna hai.

## In-memory database matlab kya hota hai

Normal database data ko disk par rakhta hai. Disk se data laane me time lagta hai.

In-memory database data ko RAM me rakhta hai. RAM disk se bahut fast hoti hai, isliye GET aur SET jaise kaam bahut jaldi hote hain.

Lekin ek problem hai: computer band ya program crash ho jaye to RAM wala data udd sakta hai. Isi problem ko solve karne ke liye Redis me persistence hota hai, matlab data ko file me bhi likha jata hai taaki restart ke baad data wapas mil sake. RedixDB me hum baad me AOF aur RDB snapshot banayenge.

Interview line: Sir, speed ke liye data RAM me hai, aur safety ke liye persistence file me hai. Yehi Redis ka main trade-off hai.

## Phase 1 - Project generate karna

Kya kiya: start.spring.io se Maven, Java, Jar packaging aur Java 21 select karke project generate kiya. Group com.redix rakha, Artifact redixdb rakha, naam RedixDB rakha. Dependencies me kuch select nahi kiya.

Kyun kiya: Spring Initializr se sirf project ka ready structure mil jata hai, jaise pom.xml, src folder aur Maven wrapper. Humne koi dependency isliye nahi li kyunki humara engine Core Java se banega, Spring se nahi.

Interview me kya bolna hai: Sir, maine Spring Initializr ko sirf scaffold banane ke liye use kiya tha. Database engine ke liye maine Spring Boot use nahi kiya, kyunki main khud storage, protocol aur server banana chahta tha.

Dhyaan do: Package com.redix.redixdb bana hai. Ye bilkul sahi hai. Java me package aksar group aur artifact ko jodke banta hai.

## Phase 2 - Root folder aur backend folder

Kya kiya: Project ko Downloads me nahi rakha. Root folder RedixDB banaya aur uske andar backend folder rakha. Saara Java code backend ke andar hai. IntelliJ me bhi backend folder hi khola hai, kyunki pom.xml wahi hai.

Path: C:\Users\ASUS\Java Projects\RedixDB\backend

Kyun kiya: Root folder poore project ke liye hai. Aage isme README, docs aur interview notes aayenge. Backend folder sirf Java code ke liye hai. Isse project saaf rehta hai aur GitHub par bhi professional lagta hai.

Interview line: Sir, maine project ko root aur backend me isliye rakha hai taaki code, documentation aur aage ke modules alag-alag aur saaf rahein.

## Phase 3 - Java 21, Maven aur BUILD SUCCESS

Kya kiya: IntelliJ me project khola, Load Maven Project kiya. SDK pehle Java 26 dikh raha tha, use badalke Java 21 kiya. Phir terminal me .\mvnw.cmd clean package chalaya aur BUILD SUCCESS aaya.

Maven kya hai: Maven ek build tool hai. Ye pom.xml ko padhta hai, zaroori libraries download karta hai, code compile karta hai, test chalata hai aur jar file banata hai.

pom.xml kya hai: Ye project ki recipe hai. Isme likha hota hai project ka naam, Java version, kaunsi libraries chahiye aur build kaise hoga.

Java 21 kyun: Ye ek LTS version hai, matlab lambe samay tak support milega. Aaj kal bahut si companies Java 17 ya 21 par hain. Project bhi Java 21 par generate hua tha, isliye SDK bhi 21 rakha taaki version mismatch na ho.

BUILD SUCCESS matlab kya: Matlab code compile ho gaya, test pass ho gaye aur jar ban gayi. Setup sahi hai.

Interview line: Sir, maine Java version ko pom.xml aur IntelliJ SDK dono me ek jaisa rakha hai taaki mere laptop par chalne wala code dusri machine par bhi waisa hi chale.

## Phase 4 - Spring hatake plain Core Java banana (done)

Kya kiya: pom.xml se Spring Boot parent aur Spring starter hata diya. Uski jagah plain pom.xml lagaya jisme Java 21, JUnit, SLF4J aur Logback hai. Main class ko simple Java class banaya jo RedixDB started print karti hai. Test class ko bhi Spring test se badalke simple JUnit test banaya. Laptop par Temurin Java 21 se BUILD SUCCESS aaya, 1 test pass hua aur jar chalke RedixDB started print hua.

JUnit kyun: Testing ke liye. Jo feature banayenge, uska test likhenge taaki pata chale code sahi kaam kar raha hai ya nahi.

SLF4J aur Logback kyun: Logging ke liye. System.out.println ki jagah sahi log likhne se pata chalta hai server me kab kya hua, kahan error aaya.

Spring kyun hataya: Kyunki hum database ka engine khud bana rahe hain. Agar Spring use karte to server, dependency injection aur bahut saara kaam framework kar deta, aur hum seekh hi nahi paate ki andar hota kya hai.

Interview line: Sir, ye project framework seekhne ke liye nahi hai, ye database ke internals seekhne ke liye hai. Isliye engine Core Java me hai.

## Phase 5 - In-memory storage engine (done)

Kya banaya: storage package me DataType, ValueEntry, WrongTypeException, DataStore interface aur InMemoryDataStore class banayi. Ab SET, GET, DEL aur EXISTS kaam karte hain. Kul 8 naye test likhe, purane test ke saath kul 9 test pass hue.

Kaise banaya: Andar ConcurrentHashMap rakha hai. Key string hai, value ek ValueEntry hai jisme type, asal value aur expiry time rehta hai. GET karte samay pehle check hota hai ki key expire to nahi ho gayi. Agar expire ho gayi hai to use hata dete hain, isko lazy expiry kehte hain.

ConcurrentHashMap kyun: Kyunki aage bahut saare client ek saath data badlenge. Normal HashMap thread-safe nahi hai. ConcurrentHashMap me ek saath kaam karne par bhi data kharab nahi hota. Test me 10 thread se 1000 key ek saath daali aur ek bhi key gayab nahi hui.

ValueEntry kyun: Kyunki Redis me ek key sirf string nahi hoti. Wahi key list, set, hash ya sorted set bhi ho sakti hai. ValueEntry me type likha rehta hai, isliye galat type par WRONGTYPE error de sakte hain, bilkul Redis ki tarah.

Interview line: Sir, maine storage ko interface ke peeche rakha hai taaki kal ko andar ki implementation badalni pade to upar wala command code na badle. Aur value ke saath type aur expiry bhi rakha hai, kyunki Redis ka data model yahi hai.

## Phase 6 - Command engine (done)

Kya banaya: command package me Command interface, CommandResult, CommandRegistry aur PING, SET, GET, DEL, EXISTS commands banaye. Kul 8 naye test likhe, kul 17 test pass hue.

Kaise banaya: Har command ek alag class hai. Registry command ke naam se sahi class dhundhti hai aur use chala deti hai. Galat command par unknown command error milta hai, galat arguments par wrong number of arguments error milta hai, bilkul Redis ki tarah. Command ka naam chhota ya bada, dono chalega.

Command pattern kyun: Agar saare command ek bade if-else me likhte to 30 command ke baad code sambhalna mushkil ho jata. Ab naya command jodna matlab ek nayi class banana aur registry me jod dena. Purana code chhuna nahi padta.

CommandResult kyun: Har command ka jawab ek jaisa rakha hai, OK, error, number, value ya nil. Aage RESP protocol isi jawab ko client ke samajhne wale format me badlega.

Interview line: Sir, maine Command pattern use kiya hai taaki har command alag, test karne me aasan aur aage badhane me aasan ho. Dispatcher sirf naam dekhke sahi command chalata hai.

## Phase 7 - RESP protocol (done)

Kya banaya: protocol package me RespParser, RespEncoder aur RespException banaye. Kul 8 naye test likhe, kul 25 test pass hue.

RESP kya hai: Ye Redis ki bhasha hai. Client command ko ek khaas format me bhejta hai. Array ke liye star, bulk string ke liye dollar ka nishan, aur har line ke aakhir me CRLF hota hai. SET name ankit aise jata hai: pehle bataya jata hai ki 3 hisse hain, phir har hisse ki lambai batayi jati hai, phir asal shabd aata hai.

Lambai kyun batayi jati hai: Taaki value me space ho to bhi parser ko pata chale value kahan khatam hoti hai. Bina lambai ke hello world do alag shabd lag sakte hain.

Parser kya karta hai: Aaye hue bytes ko padhke command ke hisse banata hai, jaise SET, name, ankit. Galat format aaye to protocol error deta hai. Bahut badi array ya bahut badi value ko rokne ke liye limit bhi lagayi hai, taaki koi client server ki memory na bhar de.

Encoder kya karta hai: Command ke jawab ko RESP format me badalta hai. OK ke liye plus, error ke liye minus, number ke liye colon, value ke liye dollar aur lambai, aur khaali jawab ke liye minus one.

Inline command bhi chalta hai: Telnet se seedha PING likho to bhi jawab milega. Ye testing ke liye aasan hai.

Interview line: Sir, RESP ek simple text protocol hai jisme har value ke saath uski lambai aati hai. Isliye parser tez bhi hai aur value me space ya khaas character ho to bhi galti nahi hoti.

## Phase 8 - TCP server (done)

Kya banaya: server package me RedisServer aur ClientHandler banaye. Main class ab server chalati hai, default port 6379 hai, chaaho to dusra port bhi de sakte ho. Kul 31 test pass hue. Laptop par jar chalake live test bhi kiya: PING par +PONG aaya, SET name ankit par +OK aaya, GET name par ankit wapas aaya.

Kaise kaam karta hai: Server ek port par baithke client ka intezaar karta hai. Client connect hota hai to use thread pool ke ek thread ko de diya jata hai. Wo thread RESP parser se command padhta hai, command engine se chalata hai aur encoder se jawab bhejta hai. Ek client disconnect ho jaye to dusre client par asar nahi padta.

Thread pool kyun: Har client ke liye bina soche naya thread banana khatarnak hai, hazaar client aaye to hazaar thread memory kha jayenge. Isliye pool ki limit rakhi hai, 8 se 64 thread aur 128 ki queue. Usse zyada bheed ho to server naya client mana kar deta hai, girta nahi hai.

Redis se farak sach bolna hai: Asli Redis ek hi thread me event loop aur I/O multiplexing use karta hai. Hum abhi thread pool wala model use kar rahe hain kyunki ye samajhne me aasan hai aur Java me aam hai. Interview me ye farak khud batana hai, chhupana nahi hai.

Ek asli dikkat bhi aayi aur theek ki: Pehle jar chal hi nahi raha tha kyunki logging wali library jar ke andar nahi thi. Maven Shade plugin lagake fat jar banaya, matlab saari zaroori library ek hi jar me aa gayi. Ab java -jar se seedha server chalta hai.

Interview line: Sir, server TCP par client leta hai, har client ko bounded thread pool se handle karta hai, aur protocol, command aur storage teeno alag layer me hain. Isliye ek layer badalne se dusri nahi toot ti.

## Phase 9 - Expiry aur TTL (done)

Kya banaya: SET ke saath EX aur PX option, aur EXPIRE, TTL, PTTL, PERSIST command banaye. Background me ExpiryManager bhi chalaya jo har 100 millisecond me expired key saaf karta hai. Kul 8 naye test likhe, kul 39 test pass hue.

TTL kya hai: TTL matlab key kitni der zinda rahegi. OTP, session aur cache ke liye ye bahut kaam ka hai. SET otp 123456 EX 60 ka matlab hai OTP 60 second baad apne aap delete ho jayega.

TTL ke khaas jawab yaad rakho: Key hai hi nahi to minus 2, key hai lekin expiry nahi lagi to minus 1, expiry lagi hai to bacha hua samay. PERSIST expiry hata deta hai, key hamesha ke liye reh jati hai.

Do tareeke se expiry hoti hai. Pehla lazy expiry: Jab koi key maangta hai, tab check hota hai ki samay khatam to nahi ho gaya, ho gaya to key delete karke khaali jawab milta hai. Dusra active expiry: Background thread samay samay par expired key saaf karta rehta hai, taaki jo key koi maange hi na, wo memory me padi na rahe. Redis bhi yehi do tareeke use karta hai.

Ek sach ye bhi hai: Hamara active expiry abhi saari key check karta hai. Bahut badi database me ye mehenga padega. Redis kuch key ka sample lekar check karta hai. Interview me ye seema khud batani hai.

Interview line: Sir, expiry lazy aur active dono tareeke se hoti hai. Lazy se galat purana data kabhi nahi milta, active se memory saaf rehti hai.

## Phase 10 - Data structures (done)

Kya banaya: Lists, Sets, Hashes aur Sorted Sets banaye, kul 21 naye command. List ke liye LPUSH, RPUSH, LPOP, RPOP, LRANGE, LLEN. Set ke liye SADD, SMEMBERS, SREM, SISMEMBER, SCARD. Hash ke liye HSET, HGET, HDEL, HGETALL, HLEN. Sorted Set ke liye ZADD, ZRANGE, ZSCORE, ZREM, ZCARD. Kul 8 naye test likhe, kul 47 test pass hue.

Har data structure kab kaam aata hai: List queue aur recent activity ke liye, jisme order matter karta hai. Set unique cheezon ke liye, jaise ek user ke tags, jisme duplicate nahi chahiye. Hash ek object ke liye, jaise user ki name, city, age ek hi key me. Sorted Set leaderboard ke liye, jisme score ke hisaab se rank milta hai.

Andar kaise banaya: List ke liye ArrayDeque, Set ke liye HashSet, Hash ke liye HashMap. Sorted Set ke liye do cheez ek saath rakhi hain, HashMap se score turant milta hai aur TreeSet se order bana rehta hai. Score barabar ho to naam ke order se rakha jata hai, bilkul Redis ki tarah.

Galat type par WRONGTYPE error milta hai. String wali key par LPUSH chalao to error, list wali key par GET chalao to error. Khaali ho jane par key apne aap delete ho jati hai, Redis me bhi aisa hi hota hai.

Thread safety: Har key ke collection par lock lagta hai, taaki do client ek saath ek hi list me daalein to data kharab na ho.

Interview line: Sir, har value ke saath uska type rakha hai, isliye galat command par WRONGTYPE milta hai. Sorted Set me HashMap aur TreeSet dono rakhe hain, ek se score turant milta hai, dusre se ranking order me rehti hai.

## Phase 11 - Persistence, AOF aur RDB (done)

Kya banaya: persistence package me AofWriter, AofLoader aur RdbSnapshot banaye. SAVE, BGSAVE aur BGREWRITEAOF command bhi banaye. Server data folder me appendonly.aof aur dump.rdb rakhta hai. Kul 6 naye test likhe, kul 53 test pass hue. Laptop par live restart test bhi kiya: data daala, server band kiya, dobara chalaya, data wapas mil gaya.

AOF kya hai: Har likhne wala command ek file me judta jata hai, jaise diary. Server restart ho to file ke saare command dobara chal jate hain aur data wapas ban jata hai. Fayda ye hai ki data lagbhag kabhi nahi khota. Nuksan ye hai ki file badi hoti jati hai aur restart me samay lagta hai. Isliye BGREWRITEAOF file ko chhota kar deta hai, purani history hata ke sirf ab ka data likh deta hai.

RDB kya hai: Poori database ki ek tasveer, ek binary file me. Restart tez hota hai kyunki ek hi file padhni hai. Nuksan ye hai ki do tasveeron ke beech ka data kho sakta hai.

Expiry ka khaas dhyaan: AOF me EX 60 nahi likha jata, uski jagah woh asal samay likha jata hai jab key khatam hogi. Warna restart ke baad OTP ko dobara 60 second mil jate, jo galat hota.

Aadhi likhi file ka ilaaj: Bijli jaane se AOF ki aakhiri line aadhi reh sakti hai. Loader wahan ruk jata hai, usse pehle ka saara data bacha leta hai, server girta nahi hai.

RDB file pehle temporary file me likhi jati hai, phir ek jhatke me asal file se badli jati hai. Isse aadhi file kabhi asal nahi banti.

Interview line: Sir, AOF se data surakshit rehta hai aur RDB se restart tez hota hai. Dono ka apna fayda nuksan hai, isliye Redis dono deta hai, humne bhi dono banaye hain.

## Phase 12 - Eviction, LRU aur LFU (done)

Kya banaya: maxmemory limit, allkeys-lru, allkeys-lfu aur noeviction policy banayi. CONFIG GET, CONFIG SET aur INFO command bhi banaye. Kul 6 naye test likhe, kul 59 test pass hue.

Eviction kyun chahiye: Memory khatam ho jaye to server girna nahi chahiye. Cache me purani, kam kaam ki key hata ke nayi key ke liye jagah banayi jati hai.

LRU matlab jo key sabse lambe samay se use nahi hui, wo pehle hate gi. LFU matlab jo key sabse kam baar use hui, wo pehle hate gi. Noeviction matlab kuch mat hatao, nayi key par OOM error de do. Ye tab theek hai jab data khona bilkul nahi chahiye.

Har key ke saath aakhiri use ka samay aur kitni baar use hui, ye rakha hai. Memory ka hisaab andaaze se lagaya jata hai, key aur value ke size se. Sach ye hai ki ye andaaza hai, JVM ki asal memory nahi. Redis bhi andaaza lagata hai, lekin uska hisaab zyada sahi hota hai.

Ek seema aur: Hum victim dhundhne ke liye saari key dekhte hain. Redis kuch key ka sample lekar andaaza lagata hai, isliye tez hai. Interview me ye seema khud batani hai.

Interview line: Sir, memory limit par LRU aur LFU dono policy hain. Cache ke liye LRU aam hai, jahan kuch key baar baar kaam aati hain wahan LFU behtar hai.

## Phase 13 - Pub/Sub (done)

Kya banaya: SUBSCRIBE, UNSUBSCRIBE aur PUBLISH banaye. Ek client channel sunta hai, dusra us channel par message bhejta hai, sunne wale ko turant mil jata hai. Subscribe mode me normal command nahi chalte, sirf SUBSCRIBE, UNSUBSCRIBE, PING aur QUIT chalte hain, bilkul Redis ki tarah.

Pub/Sub kab kaam aata hai: Live notification, chat, live score, cache saaf karne ka signal. Dhyaan rahe, ye message save nahi hota. Jo client us samay connect nahi tha, use message kabhi nahi milega. Ye queue nahi hai.

Interview line: Sir, Pub/Sub me publisher aur subscriber ek dusre ko nahi jaante, channel beech me hota hai. Isse system ke hisse alag alag bante hain.

## Phase 14 - Transactions aur pipelining (done)

Kya banaya: MULTI, EXEC aur DISCARD banaye. MULTI ke baad command line me lagte hain, QUEUED jawab milta hai, EXEC par saare ek saath chalte hain. DISCARD line saaf kar deta hai. Pipelining bhi test ki, ek saath 100 command bhejke saare jawab sahi mile.

Atomic ka matlab: EXEC ke saare command bina ruke chalte hain, beech me dusre client ka command nahi ghusta. Iske liye ek lock rakha hai. Sach ye hai ki isse command ek ke baad ek chalte hain, lekin Redis bhi aise hi ek thread me chalata hai.

Ek seema: WATCH wala optimistic locking abhi nahi banaya hai. Interview me ye sach bolna hai.

Pipelining kyun tez hai: Har command ke jawab ka intezaar kiye bina agla bhej do, to network ka aana jaana bachta hai.

Interview line: Sir, transaction me command pehle queue hote hain, phir EXEC par atomic chalte hain. Pipelining se network round trip bachta hai.

## Phase 15 - Benchmarking (done)

Kya banaya: Java me khud ka benchmark tool banaya jo kai client ek saath chalata hai aur throughput aur latency naapta hai.

Asli naap, laptop par, 2026-12-11: 10 client, kul 100000 request, aadhe SET aadhe GET, localhost par, AOF chalu tha. Result: 53619 request per second, average latency 0.141 millisecond, p95 0.244 millisecond, p99 0.474 millisecond.

Ye number bolte samay tareeka bhi bolna hai: kitne client, kitni request, kahan chalaya. Bina tareeke ke number ka koi matlab nahi. Dusri machine par number alag aayega.

Interview line: Sir, maine benchmark khud chalaya hai aur uska tareeka bhi bata sakta hun. Sirf average nahi, p95 aur p99 latency bhi naapi hai kyunki average dhokha deta hai.

## Phase 16 - Docker, CI, README (done)

Kya banaya: Dockerfile, docker-compose, GitHub Actions CI aur poora README banaya. Spring ke bache hue HELP.md aur application.properties hata diye, unki jagah logback.xml lagaya. Project ab 100 percent complete hai, 65 test pass hain.

Docker kyun: Ek command se server chal jata hai, Java install karne ki zaroorat nahi. Data volume me rehta hai, container band ho jaye to bhi data nahi khota. Image do hisse me banti hai, pehle build, phir sirf chalane wala hissa, isliye image chhoti rehti hai. Server root user se nahi chalta, ye suraksha ki achhi aadat hai.

CI kyun: Har push par GitHub khud build aur test chalata hai. Code tootta hai to turant pata chal jata hai, interviewer ko bhi dikhta hai ki project sambhal ke rakha hai.

README me kya hai: Project kya hai, kaise chalaye, saare 44 command, benchmark ka number tareeke ke saath, design ke faisle aur imaandari se seemayein. Seemayein likhna kamzori nahi hai, interviewer ko yehi pasand aata hai ki tumhe pata hai kya nahi banaya.

## Final summary, interview ke liye

RedixDB ek Redis-inspired in-memory database hai jo Java 21 me scratch se banaya hai. RESP protocol, TCP server, 44 command, expiry, Lists Sets Hashes Sorted Sets, AOF aur RDB persistence, LRU LFU eviction, Pub/Sub, transactions, pipelining, benchmarking, Docker aur CI, sab hai. 65 test pass hain. Benchmark me laptop par 10 client se 100000 request me 53619 request per second aaye, p99 latency 0.474 millisecond rahi.

Jo nahi banaya, wo bhi yaad rakho: WATCH, replication, clustering, ACL, TLS nahi hai. Redis event loop use karta hai, hum thread pool use karte hain. Ye sach bolna hai.
Phir RESP protocol banega, jisse client Redis wale tareeke se baat karega.
Phir TCP server banega, jisse bahut saare client ek saath connect honge.
Phir expiry aur TTL aayega, matlab key kuch samay baad apne aap delete ho jayegi.
Phir Lists, Sets, Hashes aur Sorted Sets banenge.
Phir persistence aayega, AOF log aur RDB snapshot, taaki restart ke baad data wapas mile.
Last me LRU eviction, Pub/Sub, benchmarking, Docker aur GitHub Actions aayega.

Interview line: Sir, maine project ko phase me baanta hai taaki har phase ke baad main use test karke verify kar sakun. Main ek saath poora code nahi likh raha.

## Interview ke sawal aur seedhe jawab

Sawal: Redis fast kyun hai?
Jawab: Kyunki data RAM me hai, commands simple hain, aur Redis ek hi thread me event loop se bahut saare client handle karta hai, isliye lock ka jhanjhat kam hota hai.

Sawal: Tumne HashMap kyun nahi use kiya, ConcurrentHashMap kyun?
Jawab: Kyunki bahut saare client ek saath ek hi map ko badlenge. Normal HashMap thread-safe nahi hai, data kharab ho sakta hai. ConcurrentHashMap is kaam ke liye bana hai.

Sawal: Data RAM me hai to restart par kya hoga?
Jawab: Isi liye persistence banayenge. AOF me har write command file me likha jayega aur RDB me poora snapshot liya jayega. Restart par file padhke data wapas RAM me aa jayega.

Sawal: Spring Boot kyun nahi use kiya?
Jawab: Sir, Spring Boot web application ke liye achha hai, lekin main yahan database engine banana seekh raha hun. Framework use karta to asal kaam framework kar deta.

Sawal: Abhi project me kya ban chuka hai?
Jawab: Sach bolna hai. Abhi setup, Java 21 configuration aur build success ho chuka hai. Storage engine agla phase hai. Jo ban chuka hai wahi bolna hai, aage ka plan alag se batana hai.

## Yaad rakhne wali baatein

1. Jo feature bana nahi hai, interview me ye mat bolo ki ban gaya hai. Plan bol sakte ho, jhooth nahi.
2. Har phase ke baad test chalana hai. Bina test ke feature complete nahi maanna hai.
3. Benchmark ke number kabhi banana nahi hai. Jo number sach me aayega, wahi likhna hai.
4. Har design ka ek kyun hona chahiye. Interviewer code se zyada tumhari soch dekhta hai.
