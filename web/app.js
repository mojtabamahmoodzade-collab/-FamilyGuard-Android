const $=s=>document.querySelector(s);
const STORAGE_KEY="fg_children_v2";
let children=[];
try{const saved=JSON.parse(localStorage.getItem(STORAGE_KEY)||"[]");children=Array.isArray(saved)?saved:[]}catch{children=[]}
let activePage="overview";
const titles={overview:"نمای کلی",children:"فرزندان",devices:"دستگاه‌ها",time:"زمان استفاده",safety:"امنیت اینترنت",location:"موقعیت مکانی",reports:"گزارش‌ها"};
const save=()=>localStorage.setItem(STORAGE_KEY,JSON.stringify(children));
const esc=value=>String(value??"").replace(/[&<>"']/g,ch=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[ch]));
const faNum=n=>String(n).replace(/[0-9]/g,d=>"۰۱۲۳۴۵۶۷۸۹"[+d]);
const empty=(title,desc,action="")=>`<div class="empty-state"><b>${title}</b><p>${desc}</p>${action}</div>`;
function overview(){
 const count=children.length;
 return `
 <div class="stats-grid">
  <div class="stat-card"><div class="stat-head">فرزندان ثبت‌شده <span class="stat-icon">♧</span></div><div class="stat-value">${faNum(count)}</div><div class="stat-foot">پروفایل‌های ذخیره‌شده در این مرورگر</div></div>
  <div class="stat-card"><div class="stat-head">دستگاه‌های متصل <span class="stat-icon">▣</span></div><div class="stat-value">۰</div><div class="stat-foot">هنوز دستگاهی متصل نشده است</div></div>
  <div class="stat-card"><div class="stat-head">زمان استفاده <span class="stat-icon">◷</span></div><div class="stat-value">—</div><div class="stat-foot">پس از اتصال دستگاه نمایش داده می‌شود</div></div>
  <div class="stat-card"><div class="stat-head">وضعیت حفاظت <span class="stat-icon">◇</span></div><div class="stat-value">راه‌اندازی نشده</div><div class="stat-foot">هیچ محدودیتی روی دستگاه اعمال نشده است</div></div>
 </div>
 <div class="dashboard-grid"><div>
  <div class="panel"><div class="panel-head"><h3>پروفایل فرزندان</h3><button class="secondary-btn" data-go="children">مدیریت فرزندان</button></div>
   <div class="child-list">${count?children.map(c=>`<div class="child-row"><div class="child-avatar">${esc(c.name).slice(0,1)}</div><div class="child-info"><b>${esc(c.name)}</b><small>${faNum(c.age)} سال • ${esc(c.device||"دستگاهی ثبت نشده")}</small></div><span class="status">ثبت‌شده</span></div>`).join(""):empty("هنوز فرزندی ثبت نشده است","برای شروع، پروفایل فرزند را اضافه کنید.","<button class='primary-btn' id='addChildEmpty'>＋ افزودن فرزند</button>")}</div>
  </div>
  <div class="panel"><div class="panel-head"><h3>زمان استفاده هفتگی</h3><span class="panel-sub">گزارش واقعی پس از اتصال دستگاه</span></div>${empty("هنوز گزارشی وجود ندارد","با اتصال مجاز دستگاه فرزند، گزارش‌های قابل‌مشاهده در این بخش نمایش داده می‌شوند.")}</div>
 </div><div>
  <div class="panel"><div class="panel-head"><h3>میانبرهای مدیریتی</h3></div><div class="quick-list">
   <button class="quick-item" data-go="time">◷ برنامه‌ریزی زمان استفاده <span>›</span></button>
   <button class="quick-item" data-go="safety">◇ تنظیمات امنیت اینترنت <span>›</span></button>
   <button class="quick-item" data-go="location">⌖ موقعیت مکانی با رضایت <span>›</span></button>
   <button class="quick-item" data-go="reports">▤ گزارش‌های خانواده <span>›</span></button>
  </div></div>
  <div class="panel"><div class="panel-head"><h3>وضعیت اتصال</h3><span class="panel-sub">بدون اتصال</span></div><p class="muted" style="line-height:2">این پیش‌نمایش هنوز به سرور یا دستگاه فرزند متصل نیست. هیچ پایش یا محدودیتی در پس‌زمینه انجام نمی‌شود. اتصال آینده باید با اطلاع کاربر دستگاه و مجوزهای سیستم‌عامل انجام شود.</p></div>
 </div></div>`;
}
function childrenPage(){
 return `<h2 class="page-heading">مدیریت فرزندان</h2><p class="page-desc">پروفایل‌های خانواده را اضافه و مدیریت کنید. اطلاعات این نسخه فقط در همین مرورگر ذخیره می‌شود.</p>
 <div class="cards-grid">${children.map(c=>`<div class="child-card"><div class="child-card-top"><div class="child-avatar">${esc(c.name).slice(0,1)}</div><div><h3>${esc(c.name)}</h3><p>${faNum(c.age)} ساله</p></div><span class="status">ثبت‌شده</span></div><div class="child-meta"><span>▣ ${esc(c.device||"دستگاهی ثبت نشده")}</span><button class="secondary-btn" data-delete-child="${c.id}" type="button">حذف پروفایل</button></div></div>`).join("")||empty("فهرست فرزندان خالی است","هنوز پروفایلی اضافه نکرده‌اید. برای شروع روی افزودن فرزند بزنید.")}</div>
 <p style="margin-top:18px"><button class="primary-btn" id="addChildInline">＋ افزودن فرزند</button></p>`;
}
const configs={
 devices:["دستگاه‌ها","برای اتصال دستگاه، نسخه همراه FamilyGuard باید نصب و با اطلاع کاربر دستگاه از طریق فرایند جفت‌سازی متصل شود.",["افزودن دستگاه","درخواست اتصال","راهنمای جفت‌سازی"]],
 time:["زمان استفاده","قوانین زیر فعلاً فقط به‌صورت پیش‌نویس در این مرورگر ذخیره می‌شوند و روی هیچ دستگاهی اعمال نمی‌شوند.",["محدودیت روزانه","برنامه خواب و استراحت","زمان‌بندی روزهای مدرسه"]],
 safety:["امنیت اینترنت","تنظیمات پیشنهادی باید شفاف، متناسب با سن و قابل توضیح برای فرزند باشند. این گزینه‌ها فعلاً روی اینترنت اعمال نمی‌شوند.",["فعال‌سازی پیشنهاد فیلتر وب","فهرست سایت‌های مجاز","گزارش رویدادهای امنیتی"]],
 location:["موقعیت مکانی","موقعیت فقط با اطلاع کاربر دستگاه، رضایت او و پس از اعطای مجوز مکان قابل نمایش خواهد بود.",["اشتراک‌گذاری موقعیت با رضایت","مناطق امن خانواده","اعلان ورود و خروج"]],
 reports:["گزارش‌ها","گزارش واقعی پس از اتصال دستگاه و دریافت داده‌های مجاز در دسترس خواهد بود.",["گزارش زمان استفاده","خلاصه هفتگی","رویدادهای امنیتی"]]
};
function pageBody(){
 if(activePage==="overview")return overview();
 if(activePage==="children")return childrenPage();
 const [heading,desc,items]=configs[activePage];
 return `<h2 class="page-heading">${heading}</h2><p class="page-desc">${desc}</p><div class="panel">${items.map((item,i)=>{const key="fg_"+activePage+"_"+i;return `<div class="setting-row"><div><b>${item}</b><small>${i===0?"پیش‌نویس محلی؛ هنوز روی دستگاهی اجرا نمی‌شود.":"تنظیم محلی و آزمایشی؛ اتصال واقعی هنوز فعال نیست."}</small></div><button class="switch ${localStorage.getItem(key)==="true"?"on":""}" data-toggle="${i}" aria-label="${item}" aria-pressed="${localStorage.getItem(key)==="true"}"></button></div>`}).join("")}</div>`;
}
function render(){
 $("#pageTitle").textContent=titles[activePage];$("#pageContent").innerHTML=pageBody();
 document.querySelectorAll(".nav-item").forEach(b=>b.classList.toggle("active",b.dataset.page===activePage));
 document.querySelectorAll("[data-go]").forEach(b=>b.onclick=()=>navigate(b.dataset.go));
 const add=$("#addChildInline");if(add)add.onclick=openModal;
 const emptyAdd=$("#addChildEmpty");if(emptyAdd)emptyAdd.onclick=openModal;
}
function navigate(page){activePage=page;$("#sidebar").classList.remove("open");render();}
function openModal(){$("#modal").hidden=false;$("#childName").focus();}
function closeModal(){$("#modal").hidden=true;$("#childForm").reset();}
$("#navigation").addEventListener("click",e=>{const b=e.target.closest("[data-page]");if(b)navigate(b.dataset.page);});
$("#pageContent").addEventListener("click",e=>{
 const del=e.target.closest("[data-delete-child]");
 if(del){const id=Number(del.dataset.deleteChild);if(confirm("این پروفایل از همین مرورگر حذف شود؟")){children=children.filter(c=>c.id!==id);save();render();}return;}
 const b=e.target.closest("[data-toggle]");
 if(b){const k="fg_"+activePage+"_"+b.dataset.toggle;const val=localStorage.getItem(k)!=="true";localStorage.setItem(k,String(val));b.classList.toggle("on",val);b.setAttribute("aria-pressed",String(val));}
});
$("#addChildTop").onclick=openModal;$("#closeModal").onclick=closeModal;$("#cancelModal").onclick=closeModal;
$("#modal").addEventListener("click",e=>{if(e.target.id==="modal")closeModal();});
document.addEventListener("keydown",e=>{if(e.key==="Escape"&&!$("#modal").hidden)closeModal();});
$("#childForm").addEventListener("submit",e=>{
 e.preventDefault();const name=$("#childName").value.trim();const age=Number($("#childAge").value);
 if(!name||!Number.isInteger(age)||age<1||age>18){alert("نام و سن معتبر را وارد کنید.");return;}
 children.push({id:Date.now(),name,age,device:$("#childDevice").value.trim()});save();closeModal();navigate("children");
});
$("#menuBtn").onclick=()=>$("#sidebar").classList.toggle("open");$("#dismissNotice").onclick=()=>$("#notice").remove();
$("#helpBtn").onclick=()=>alert("این نسخه پیش‌نمایش وب است. برای راه‌اندازی واقعی، حساب امن و اتصال شفاف دستگاه‌ها باید پیاده‌سازی شود.");
$("#notifBtn").onclick=()=>alert("در این نسخه هنوز اعلان واقعی فعال نیست.");
$("#logoutBtn").onclick=()=>alert("ورود و خروج واقعی پس از اتصال سامانه احراز هویت فعال می‌شود.");
render();
