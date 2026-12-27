vec4 blurInternal(sampler2D texture, vec2 texOffset, vec2 st, float numBlurPixelsPerSide)
        {
            if(strength <= 0.0)
                return vec4(0,0,0,0);
            const float PI = 3.14159265;
            //To get gauss(x) <= gauss(0)*0.1
            //x>=sigma*sqrt(2*ln10) = 2.14596602...
            //If you want to get gauss(x) <= gauss(0)*0.01 to get more dedicated result,
            //x>=2.0*sigma*sqrt(ln10) = 3.03485425....
            //currently, in my thought, 0.1 of the center pixel will be enough.
            float adjSigma = numBlurPixelsPerSide / 2.14596602;

            highp vec3 incrementalGaussian;
            incrementalGaussian.x = 1.0 / (sqrt(2.0 * PI) * adjSigma);
            incrementalGaussian.y = exp(-0.5 / (adjSigma * adjSigma));
            incrementalGaussian.z = incrementalGaussian.y * incrementalGaussian.y;

            vec4 avgValue = vec4(0.0, 0.0, 0.0, 0.0);
            highp float coefficientSum = 0.0;

            avgValue += (texture2DCv(texture,st).rgba * incrementalGaussian.x);
            coefficientSum += incrementalGaussian.x;

            for (float i = 1.0; i <= numBlurPixelsPerSide; i += 2.0) {

                float offset0 = i;
                float offset1 = i + 1.0;

                incrementalGaussian.xy *= incrementalGaussian.yz;
                coefficientSum += (2.0 * incrementalGaussian.x);
                float weight0 = incrementalGaussian.x;
                incrementalGaussian.xy *= incrementalGaussian.yz;
                coefficientSum += (2.0 * incrementalGaussian.x);
                float weight1 = incrementalGaussian.x;
                float weightL = weight0 + weight1;
                float offsetL = (offset0*weight0 + offset1*weight1) / weightL;
                vec2 stL = st - offsetL * texOffset;//clamp(st - offsetL * texOffset, vec2(0.0, 0.0), vec2(1.0,1.0));
                vec2 stR = st + offsetL * texOffset;//clamp(st + offsetL * texOffset, vec2(0.0, 0.0), vec2(1.0, 1.0));
                avgValue += (texture2DCv(texture, stL) * weightL);
                avgValue += (texture2DCv(texture, stR) * weightL);
            }

            return avgValue / coefficientSum;
        }
        void main() {
            if( acPass == 0 ) {
            vec4 texColor = texture2DCv(inputImg.texture,acScreenNorm);
            vec4 lift = mix(texture2DCv(comp.texture,acScreenNorm)*texColor.a,texColor,fill);
            
                gl_FragColor = mode? lift : texture2DCv(inputImg.texture, acScreenNorm.st);
            }
            else if( acPass==1 ) {
                float kernelSize = strength / 2.0 * 1.14 / 4.0 / 3.0 * length(acPreviewSize);
                vec2 texOffset = vec2(1.0/downImg.size.x, 0.0);
                gl_FragColor = blurInternal(downImg.texture, texOffset, acScreenNorm.st, kernelSize);
            } else if( acPass==2 ) {
                float kernelSize = strength / 2.0 * 1.14 / 4.0 / 3.0 * length(acPreviewSize);
                vec2 texOffset = vec2(0.0, 1.0/hblur.size.y);
                vec4 result = blurInternal(hblur.texture, texOffset, acScreenNorm.st, kernelSize);
                
                vec4 texColor = texture2DCv(inputImg.texture,acScreenNorm);
                vec4 lift = mix(texture2DCv(comp.texture,acScreenNorm)*texColor.a,texColor,fill);
                vec4 final = mode? lift : texture2DCv(inputImg.texture, acScreenNorm.st);
                
                gl_FragColor = strength <= 0.0 ? final : result;
            } else {
                gl_FragColor = texture2DCv(vblur.texture, acScreenNorm.st);
            }
        }
