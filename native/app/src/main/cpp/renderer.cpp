// Each TextureView owns one EGL window and context. Creation, submission and
// destruction all run on the same worker, never on the Android UI thread.
#include <EGL/egl.h>
#include <GLES2/gl2.h>
#include <android/asset_manager_jni.h>
#include <android/native_window_jni.h>
#include <new>
#include <cstdlib>
#include <android/log.h>
#include <arpa/inet.h>
#include <cmath>
#include <cstring>

namespace {
constexpr char vertex[] = R"(
attribute vec3 pos;
attribute vec4 normalId;
uniform vec4 viewAngles;
uniform vec2 scale;
uniform vec2 wheel;
uniform vec3 paint;
uniform vec3 palette[13];
varying lowp vec3 color;
void main(){
    float side=wheel.y;
    float axis=side==0.0?1.0:-side;
    vec3 p=pos*0.0001;
    if(side!=0.0) p.xy=p.xy*1.065+vec2(wheel.x,0.293);
    p.z=p.z*axis+0.697*side;
    vec2 dir=viewAngles.xy;
    float c=viewAngles.z,d=viewAngles.w;
    float dist=dot(p.xz,dir);
    float y=p.y-0.69;
    // Match the mirrored Canvas projection in Android screen coordinates.
    gl_Position=vec4(-scale*vec2(dot(p.xz,vec2(dir.y,-dir.x)),c*dist-d*y),-0.4*(c*y+d*dist),1.0);
    vec3 n=normalId.xyz*vec3(1.,1.,axis)/126.;
    float facing=dot(n.xz,dir)*d+n.y*c;
    if(facing<0.) n=-n;
    float light=max(0.,dot(n,vec3(.45,.82,.35)));
    float lift=clamp((p.y-.28)/.72,0.,1.);
    float edge=clamp(1.-abs(facing),0.,1.);
    int id=int(normalId.w);
    vec3 base=palette[id];
    float gain=.76+.35*light;
    float shine=11.*light;
    if(id==2){
        base=paint;
        gain=(.56+.28*light+.12*n.y)*(.61+.39*lift);
        shine=(5.+22.*light+29.*edge*edge)*lift;
    }else if(id>=10){
        gain=.37+.26*n.y;
        shine=4.+8.*light+21.*clamp((p.y-.88)/.51,0.,1.)+7.*edge;
    }else if(id==1) gain=.48+.48*light;
    else if(id==0 || id==4 || id==5) shine=4.*light;
    color=clamp((base*gain+shine)/255.,0.,1.);
})";
constexpr char fragment[] = R"(
precision mediump float;
varying lowp vec3 color;
void main(){ gl_FragColor=vec4(color,1.); }
)";
constexpr const char* names[]={"base.mesh","C1.mesh","Aygo.mesh","107.mesh","five.mesh","three.mesh","wheel.mesh"};
constexpr int colors[]={0x191c21,0xc0c9d6,0,0xeb2632,0x15181c,0x12161a,0xe2f3ff,
                        0xd02231,0xc5d5e0,0x536375,0x080f1c,0x172b40,0x20344a};
struct Part {
    GLuint buffers[2]{};
    GLsizei count=0;
    bool load(AAssetManager* manager,int index){
        AAsset* asset=AAssetManager_open(manager,names[index],AASSET_MODE_BUFFER);
        if(!asset)return false;
        const auto* data=static_cast<const unsigned char*>(AAsset_getBuffer(asset));
        const auto length=AAsset_getLength(asset);
        bool ok=false;
        if(data && length>8){
            uint32_t sizes[2];
            memcpy(sizes,data,8);
            uint32_t v=ntohl(sizes[0]),f=ntohl(sizes[1]);
            if(v && f && v%10==0 && f%6==0 && v<=655360 && f<8000000 && 8+v+f==static_cast<uint32_t>(length)){
                glGenBuffers(2,buffers);
                glBindBuffer(GL_ARRAY_BUFFER,buffers[0]);
                glBufferData(GL_ARRAY_BUFFER,v,data+8,GL_STATIC_DRAW);
                glBindBuffer(GL_ELEMENT_ARRAY_BUFFER,buffers[1]);
                glBufferData(GL_ELEMENT_ARRAY_BUFFER,f,data+8+v,GL_STATIC_DRAW);
                count=f/2;
                ok=glGetError()==GL_NO_ERROR;
            }
        }
        AAsset_close(asset);
        return ok;
    }
};
struct Renderer {
    EGLDisplay display=EGL_NO_DISPLAY;
    EGLContext context=EGL_NO_CONTEXT;
    EGLConfig config=nullptr;
    EGLSurface surface=EGL_NO_SURFACE;
    Part parts[7]{};
    GLuint program=0;
    GLint angles,scale,paint,wheel;
    ANativeWindow* window=nullptr;

    void close(){
        if(display!=EGL_NO_DISPLAY){
            eglMakeCurrent(display,EGL_NO_SURFACE,EGL_NO_SURFACE,EGL_NO_CONTEXT);
            if(surface)eglDestroySurface(display,surface);
            if(context)eglDestroyContext(display,context);
            eglTerminate(display);
            eglReleaseThread();
        }
        if(window)ANativeWindow_release(window);
    }
    bool shader(GLenum kind,const char* src){
        GLuint id=glCreateShader(kind);
        glShaderSource(id,1,&src,nullptr);
        glCompileShader(id);
        GLint ok=0;
        glGetShaderiv(id,GL_COMPILE_STATUS,&ok);
        if(ok)glAttachShader(program,id);
        glDeleteShader(id);
        return ok;
    }
    bool init(JNIEnv* env,jobject target){
        window=ANativeWindow_fromSurface(env,target);
        if(!window)return false;
        display=eglGetDisplay(EGL_DEFAULT_DISPLAY);
        if(!eglInitialize(display,nullptr,nullptr))return false;
        // Try antialiasing first. Some older head units expose only single-sample RGBA.
        for(int samples=4;samples>=0;samples-=2){
            EGLint attrs[]={EGL_SURFACE_TYPE,EGL_WINDOW_BIT,EGL_RENDERABLE_TYPE,EGL_OPENGL_ES2_BIT,
                EGL_RED_SIZE,8,EGL_GREEN_SIZE,8,EGL_BLUE_SIZE,8,EGL_ALPHA_SIZE,8,EGL_DEPTH_SIZE,16,
                EGL_SAMPLES,samples,EGL_NONE};
            EGLint count=0;
            if(eglChooseConfig(display,attrs,&config,1,&count) && count==1)break;
            config=nullptr;
        }
        if(!config)return false;
        EGLint options[]={EGL_CONTEXT_CLIENT_VERSION,2,EGL_NONE};
        context=eglCreateContext(display,config,EGL_NO_CONTEXT,options);
        if(!context)return false;
        surface=eglCreateWindowSurface(display,config,window,nullptr);
        if(!surface || !eglMakeCurrent(display,surface,surface,context))return false;
        eglSwapInterval(display,1);
        program=glCreateProgram();
        if(!shader(GL_VERTEX_SHADER,vertex)||!shader(GL_FRAGMENT_SHADER,fragment))return false;
        glBindAttribLocation(program,0,"pos");
        glBindAttribLocation(program,1,"normalId");
        glLinkProgram(program);
        GLint ok=0;
        glGetProgramiv(program,GL_LINK_STATUS,&ok);
        if(!ok)return false;
        glUseProgram(program);
        angles=glGetUniformLocation(program,"viewAngles");
        scale=glGetUniformLocation(program,"scale");
        wheel=glGetUniformLocation(program,"wheel");
        paint=glGetUniformLocation(program,"paint");
        GLfloat palette[39];
        for(int i=0;i<39;i++)palette[i]=(colors[i/3]>>(16-8*(i%3)))&255;
        glUniform3fv(glGetUniformLocation(program,"palette[0]"),13,palette);
        glEnable(GL_DEPTH_TEST);
        glDisable(GL_DITHER);
        glEnableVertexAttribArray(0);
        glEnableVertexAttribArray(1);
        EGLint samples=0;
        eglGetConfigAttrib(display,config,EGL_SAMPLES,&samples);
        __android_log_print(ANDROID_LOG_INFO,"C1Render","EGL window, samples=%d: %s",samples,glGetString(GL_RENDERER));
        return glGetError()==GL_NO_ERROR;
    }
    bool draw(AAssetManager* manager,int w,int h,int model,int doors,int rgb,float yaw,float pitch,float k){
        if(!manager || model<1 || model>3 || (doors!=4 && doors!=5))return false;
        if(w<=0 || h<=0)return false;
        EGLint sw=0,sh=0;
        if(!eglQuerySurface(display,surface,EGL_WIDTH,&sw) ||
           !eglQuerySurface(display,surface,EGL_HEIGHT,&sh) || sw<=0 || sh<=0)return false;
        glViewport(0,0,sw,sh);
        glClear(GL_COLOR_BUFFER_BIT|GL_DEPTH_BUFFER_BIT);
        glUniform4f(angles,sinf(yaw),cosf(yaw),sinf(pitch),cosf(pitch));
        glUniform2f(scale,2*k/w,2*k/h);
        glUniform3f(paint,(rgb>>16)&255,(rgb>>8)&255,rgb&255);
        const int indices[]={0,model,doors,6,6,6,6};
        for(int i=0;i<7;i++){
            Part& part=parts[indices[i]];
            if(!part.count && !part.load(manager,indices[i]))return false;
            glUniform2f(wheel,i%2?-1.317f:1.104f,i<3?0.f:i<5?-1.f:1.f);
            glBindBuffer(GL_ARRAY_BUFFER,part.buffers[0]);
            glBindBuffer(GL_ELEMENT_ARRAY_BUFFER,part.buffers[1]);
            glVertexAttribPointer(0,3,GL_SHORT,GL_FALSE,10,nullptr);
            glVertexAttribPointer(1,4,GL_BYTE,GL_FALSE,10,reinterpret_cast<void*>(6));
            glDrawElements(GL_TRIANGLES,part.count,GL_UNSIGNED_SHORT,nullptr);
        }
        return glGetError()==GL_NO_ERROR;
    }
};
}
extern "C" JNIEXPORT jlong JNICALL
Java_com_c1drive_dashboard_NativeCar_open(JNIEnv* env,jobject,jobject surface){
    // Placement construction keeps the exception-based C++ allocator out of the APK.
    void* memory=std::malloc(sizeof(Renderer));
    if(!memory)return 0;
    auto* renderer=new(memory) Renderer;
    if(!renderer->init(env,surface)){
        renderer->close();
        renderer->~Renderer();
        std::free(renderer);
        return 0;
    }
    return reinterpret_cast<jlong>(renderer);
}

extern "C" JNIEXPORT void JNICALL
Java_com_c1drive_dashboard_NativeCar_release(JNIEnv*,jobject,jlong handle){
    auto* renderer=reinterpret_cast<Renderer*>(handle);
    if(renderer){
        renderer->close();
        renderer->~Renderer();
        std::free(renderer);
    }
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_c1drive_dashboard_NativeCar_present(JNIEnv* env,jobject,jlong handle,jobject assets,
        jint w,jint h,jint model,jint doors,jint paint,jfloat yaw,jfloat pitch,jfloat projection){
    auto* renderer=reinterpret_cast<Renderer*>(handle);
    if(!renderer || !renderer->draw(AAssetManager_fromJava(env,assets),w,h,model,doors,paint,yaw,pitch,projection))
        return false;
    return eglSwapBuffers(renderer->display,renderer->surface)==EGL_TRUE;
}
