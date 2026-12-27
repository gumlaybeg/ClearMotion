vec4 newLayer( vec4 a, vec4 b) { return a * (1. - b.a) + b;  }
    mat2 rot2m(float a){ float s = sin(a); float c = cos(a); return mat2(c, -s, s, c); }
    vec2 l2s( vec2 v ) { return (vec4(v,0.,1.)*acLayerToScreen).xy; }
    #define fragCoord gl_FragCoord.xy
    
   /////////////////////////
   
         vec2 rotateVec2(vec2 v, float r) {
           vec2 cs = vec2(cos(r), sin(r));
           return vec2(v.x * cs.x - v.y * cs.y, v.x * cs.y + v.y * cs.x);
         }
         
         vec3 calculateReflectionAndRefraction(vec2 texCoord, vec3 viewDir, vec3 normall) {
         
             // Refleksi
             vec3 reflected = reflect(viewDir, normall);
             
             vec2 v_texCoordX = acScreenNorm.st;
             v_texCoordX = v_texCoordX * 2.0 - 1.0;
             v_texCoordX *= (-0.35 * 0.5 + 0.5) * 2.0;
             v_texCoordX = v_texCoordX * 0.5 + 0.5;
             // v_texCoordX *= 0.75;
             // v_texCoordX += vec2((-25.0), (25.0))*vec2(-1.,1.)/500.;

             vec3 reflectionColor = texture2DCv(inputImg.texture, v_texCoordX + reflected.xy * 0.05).rgb;
         
             // Refraksi
             vec3 refracted = refract(viewDir, normall, 1.0 / 1.33);
             vec3 refractionColor = texture2DCv(noisexxx.texture, texCoord + refracted.xy * 0.05).rgb;
         
             // Gabungkan warna refleksi dan refraksi
             vec3 color = mix(reflectionColor, refractionColor, 0.5);
             return color;
         }
         
   /////////////////////////
    void main ()
    {
            
        vec4 texColor = texture2DCv(inputImg.texture,acScreenNorm);
        vec4 texColorX = vec4(0.0,0.0,0.0,1.0) * texColor.a;
        vec4 texColorY = vec4(1.0,1.0,1.0,1.0) * texColor.a;
        
        vec2 image_size = getTexSize(inputImg.size);
        vec2 iResolution = vec2(acScreenSize.x, acScreenSize.y);
        vec3 iMouse = vec3(0.5, 0.5, 0.5);
        float iTime = autop? PROGRESS + (acTime*SPEED) : PROGRESS;
                        
        /////////////////////////
        
    	vec4 fragColor;
    	
           float g_Time = iTime;
           
         vec2 shader_TexCoord  = vec2(acScreenNorm.x, 1.0 - acScreenNorm.y);
         
                 
                 vec2 v_TexCoord;
                 v_TexCoord = ((vec2(acScreenNorm.x,1.0-acScreenNorm.y)*acScreenSize)-acLayerCenter)/acLayerSize;
                 v_TexCoord.y *=acLayerSize.y/acLayerSize.x;
                 
                 v_TexCoord /= 1.0;
                 v_TexCoord *= rot2m((0.0+angle)*0.0174533);
                 v_TexCoord += vec2((0.0+position.x), (0.0+position.y))*vec2(-1.,1.)/500.;
                 vec2 scaleVec;
                 scaleVec = vec2(1.0*stretch.x,1.0*stretch.y);
                 v_TexCoord /= scaleVec;
         
         vec2 g_Texture0Resolution = acScreenSize;  

         vec2 coordsRotated = v_TexCoord.xy;  
         vec2 coordsRotated2 = v_TexCoord.xy * 1.333;  
           
         vec2 scroll = rotateVec2(vec2(0, 1), g_Direction) * g_ScrollSpeed * g_ScrollSpeed * g_Time;  
           
         vec4 v_TexCoordRipple = vec4(0.0); 
         v_TexCoordRipple.xy = coordsRotated + g_Time * g_AnimationSpeed * g_AnimationSpeed + scroll;  
         v_TexCoordRipple.zw = coordsRotated2 - g_Time * g_AnimationSpeed * g_AnimationSpeed + scroll;  
         v_TexCoordRipple *= g_Amount;  
          
         float rippleTextureAdjustment = (g_Texture0Resolution.x / g_Texture0Resolution.y);  
         v_TexCoordRipple.xz *= rippleTextureAdjustment;  
         v_TexCoordRipple.yw *= g_Distance;  
           
         float mask = 0.0;
         float feather = g_Feather/4.0;
         if(shader_TexCoord.y > g_Steps){
              float dist = shader_TexCoord.y - g_Steps;
              if(dist < feather){
                  mask =  dist/feather;
              }else{
                  mask = 1.0;
              }
         }
         vec4 rippleCoords = v_TexCoordRipple; 
         
         vec3 n1 = texture2DCv(noisexx.texture, rippleCoords.xy).xyz * 2.0 - 1.0;  
         vec3 n2 = texture2DCv(noisexx.texture, rippleCoords.zw).xyz * 2.0 - 1.0;  
         
         vec3 normal = normalize(vec3(n1.xy + n2.xy, n1.z));  
           
         vec2 texCoord = shader_TexCoord;  
         texCoord.xy += normal.xy * g_Strength * g_Strength * mask;  
         
         texCoord += vec2((0.0+positionn.x), (-200.0-positionn.y))*vec2(-1.,1.)/500.;
           
         vec4 color1 = mix(texColorX, texture2DCv(inputImg.texture, texCoord), INT); 
         vec4 color2 = texture2DCv(inputImg.texture, acScreenNorm.st); 
         
         fragColor = mix( color2, color1,mask);
         //////////////////////////
         
                 vec2 strxid;
                 strxid = ((vec2(acScreenNorm.x,1.0-acScreenNorm.y)*acScreenSize)-acLayerCenter)/acLayerSize;
                 strxid.y *=acLayerSize.y/acLayerSize.x;
                 strxid += vec2((0.0), (0.0-(acTime*(g_AnimationSpeed*500.))))*vec2(-1.,1.)/500.;
                      
             vec3 normall = texture2DCv(noisexx.texture, acScreenNorm.st).rgb * 2.0 - 1.0;
             vec3 viewDir = normalize(vec3(strxid - 0.5, 1.0));
             vec3 color = calculateReflectionAndRefraction(strxid, viewDir, normall);
         
             vec4 bgColor = vec4(color, 1.0) * texColor.a;
         //////////////////////////
         
         vec4 rColor = refbg? newLayer(bgColor, fragColor*alpha) :
         newLayer(mix(texColor, texColorY, 0.25), fragColor*alpha);
          
         gl_FragColor = mix(texColor, rColor, calpha) * texColor.a;
        
    }
