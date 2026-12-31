import {test} from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import ts from 'typescript';
const source=readFileSync(new URL('../src/lib/api/box-config-form.ts',import.meta.url),'utf8');
const {outputText}=ts.transpileModule(source,{compilerOptions:{target:ts.ScriptTarget.ES2022,module:ts.ModuleKind.ESNext}});
const {createBoxConfigFormAccessor,createDefaultBoxConfigFormValues}=await import('data:text/javascript;base64,'+Buffer.from(outputText).toString('base64'));
test('invalid or empty API secret and port cannot overwrite working settings',async()=>{
 let saved=[];
 const a=createBoxConfigFormAccessor({updateBoxConfigValues: async v=>saved.push(v)});
 const base={...createDefaultBoxConfigFormValues(),clashApiSecret:'valid_test-secret0123456789'};
 for(const secret of ['', 'abc', 'space is forbidden', 'abcdefghijklmnop#']) await assert.rejects(a.saveBoxConfigForm({...base,clashApiSecret:secret}),/API 密码/);
 for(const port of [0,65536,1.5,NaN]) await assert.rejects(a.saveBoxConfigForm({...base,clashApiPort:port}),/API 端口/);
 assert.equal(saved.length,0);
 await a.saveBoxConfigForm(base);
 assert.equal(saved.length,1);
 assert.equal(saved[0].ctr_mode,'disable');
});
